package com.zircky.fintechserver.service;

import static com.zircky.fintechserver.api.ApiModels.*;
import static com.zircky.fintechserver.service.ServiceSupport.*;

import com.zircky.fintechserver.entity.CategoryEntity;
import com.zircky.fintechserver.entity.TransactionEntity;
import com.zircky.fintechserver.entity.WalletEntity;
import com.zircky.fintechserver.repository.CategoryRepository;
import com.zircky.fintechserver.repository.AtomicTransactionResult;
import com.zircky.fintechserver.repository.TransactionRepository;
import com.zircky.fintechserver.repository.WalletRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionService {
  private final TransactionRepository transactionRepository;
  private final WalletRepository walletRepository;
  private final CategoryRepository categoryRepository;
  private final Clock clock;

  @Autowired
  public TransactionService(
      TransactionRepository transactionRepository,
      WalletRepository walletRepository,
      CategoryRepository categoryRepository) {
    this(transactionRepository, walletRepository, categoryRepository, Clock.systemUTC());
  }

  TransactionService(
      TransactionRepository transactionRepository,
      WalletRepository walletRepository,
      CategoryRepository categoryRepository,
      Clock clock) {
    this.transactionRepository = transactionRepository;
    this.walletRepository = walletRepository;
    this.categoryRepository = categoryRepository;
    this.clock = clock;
  }

  public TransactionResponse createTransaction(TransactionRequest request) {
    TransactionEntity value = transactionFrom(
        UUID.randomUUID(), request, clock.instant(), clock.instant());
    validateTransactionShape(value);
    try {
      return response(transactionRepository.createAtomic(value));
    } catch (RuntimeException exception) {
      return recoverCreatedTransaction(value.id(), exception);
    }
  }

  private TransactionResponse recoverCreatedTransaction(UUID id, RuntimeException original) {
    RuntimeException lastFailure = original;
    for (int attempt = 0; attempt < 3; attempt++) {
      try {
        var recovered = transactionRepository.findAtomicResult(id);
        if (recovered.isPresent()) return response(recovered.get());
      } catch (RuntimeException exception) {
        lastFailure = exception;
      }
    }
    if (lastFailure != original) {
      original.addSuppressed(lastFailure);
    }
    throw original;
  }

  public TransactionResponse transaction(UUID id) {
    return response(requireTransaction(id));
  }

  @Transactional
  public TransactionResponse updateTransaction(UUID id, TransactionRequest request) {
    TransactionEntity current = requireTransaction(id);
    TransactionEntity updated = transactionFrom(id, request, current.createdAt(), clock.instant());
    validateTransaction(updated, current);
    Set<UUID> ids = new java.util.HashSet<>(walletIds(current));
    ids.addAll(walletIds(updated));
    Map<UUID, WalletEntity> locked = lockWallets(ids);
    validateLockedWallets(updated, current, locked);
    apply(current, BigDecimal.ONE.negate(), locked);
    apply(updated, BigDecimal.ONE, locked);
    current.replaceWith(updated);
    transactionRepository.saveAndFlush(current);
    persistBalances(locked);
    return response(updated);
  }

  @Transactional
  public void deleteTransaction(UUID id) {
    TransactionEntity current = requireTransaction(id);
    Map<UUID, WalletEntity> locked = lockWallets(walletIds(current));
    apply(current, BigDecimal.ONE.negate(), locked);
    transactionRepository.delete(current);
    persistBalances(locked);
  }

  public PageResponse<TransactionResponse> transactions(
      Instant from, Instant to, TransactionType type, UUID categoryId, UUID walletId,
      int page, int size, String direction) {
    if (page < 0) throw badRequest("page must be zero or greater");
    if (size < 1 || size > 200) throw badRequest("size must be between 1 and 200");
    if (from != null && to != null && !from.isBefore(to)) {
      throw badRequest("from must be before to");
    }
    long total = transactionRepository.countFiltered(from, to, type, categoryId, walletId);
    var content = transactionRepository.findFiltered(from, to, type, categoryId, walletId,
        size, page * size, direction).stream().map(this::response).toList();
    int totalPages = total == 0 ? 0 : (int) ((total + size - 1) / size);
    return new PageResponse<>(content, page, size, total, totalPages);
  }

  TransactionResponse response(TransactionEntity value) {
    CategorySummary category = value.categoryId() == null ? null
        : categoryRepository.findById(value.categoryId())
        .map(item -> new CategorySummary(item.id(), item.name(), item.type(), item.color())).orElse(null);
    return new TransactionResponse(value.id(), value.type(), value.amount(), category,
        walletSummary(value.sourceWalletId()), walletSummary(value.targetWalletId()),
        value.paymentMethod(), value.comment(), value.operationDate(), value.createdAt(), value.updatedAt());
  }

  private TransactionResponse response(AtomicTransactionResult result) {
    TransactionEntity value = result.transaction();
    CategorySummary category = result.category() == null ? null : new CategorySummary(
        result.category().id(), result.category().name(), result.category().type(),
        result.category().color());
    WalletSummary source = result.sourceWallet() == null ? null : new WalletSummary(
        result.sourceWallet().id(), result.sourceWallet().name(), result.sourceWallet().type(),
        result.sourceWallet().currency());
    WalletSummary target = result.targetWallet() == null ? null : new WalletSummary(
        result.targetWallet().id(), result.targetWallet().name(), result.targetWallet().type(),
        result.targetWallet().currency());
    return new TransactionResponse(
        value.id(), value.type(), value.amount(), category, source, target,
        value.paymentMethod(), value.comment(), value.operationDate(),
        value.createdAt(), value.updatedAt());
  }

  void importTransaction(TransactionEntity value) {
    validateTransaction(value, value);
    Map<UUID, WalletEntity> locked = lockWallets(walletIds(value));
    validateLockedWallets(value, value, locked);
    apply(value, BigDecimal.ONE, locked);
    transactionRepository.saveAndFlush(value);
    persistBalances(locked);
  }

  private void validateTransaction(TransactionEntity value, TransactionEntity existing) {
    validateTransactionShape(value);
    switch (value.type()) {
      case INCOME -> requireCategoryType(value.categoryId(), CategoryType.INCOME, existing);
      case EXPENSE -> requireCategoryType(value.categoryId(), CategoryType.EXPENSE, existing);
      case TRANSFER -> {
      }
    }
  }

  private void validateTransactionShape(TransactionEntity value) {
    if (value.amount().signum() <= 0) throw badRequest("amount must be positive");
    switch (value.type()) {
      case INCOME -> requireShape(value.categoryId() != null && value.sourceWalletId() == null
              && value.targetWalletId() != null && value.paymentMethod() != null,
          "Income requires category, targetWalletId and paymentMethod");
      case EXPENSE -> requireShape(value.categoryId() != null && value.sourceWalletId() != null
              && value.targetWalletId() == null && value.paymentMethod() != null,
          "Expense requires category, sourceWalletId and paymentMethod");
      case TRANSFER -> requireShape(value.categoryId() == null && value.sourceWalletId() != null
              && value.targetWalletId() != null
              && !value.sourceWalletId().equals(value.targetWalletId())
              && value.paymentMethod() == null,
          "Transfer requires different source and target wallets without category or paymentMethod");
    }
  }

  private void validateLockedWallets(
      TransactionEntity value,
      TransactionEntity existing,
      Map<UUID, WalletEntity> locked) {
    for (UUID walletId : walletIds(value)) {
      WalletEntity wallet = locked.get(walletId);
      boolean alreadyUsed = existing != null && walletIds(existing).contains(walletId);
      if (wallet.archived() && !alreadyUsed) throw conflict("Archived wallets cannot be used");
    }
  }

  private void requireCategoryType(UUID id, CategoryType type, TransactionEntity existing) {
    CategoryEntity category = categoryRepository.findById(id)
        .orElseThrow(() -> notFound("Category", id));
    if (category.type() != type) throw badRequest("Category type must be " + type);
    boolean alreadyUsed = existing != null && Objects.equals(existing.categoryId(), id);
    if (category.archived() && !alreadyUsed) throw conflict("Archived categories cannot be used");
  }

  private void requireShape(boolean valid, String message) {
    if (!valid) throw badRequest(message);
  }

  private Map<UUID, WalletEntity> lockWallets(Set<UUID> ids) {
    Map<UUID, WalletEntity> result = new LinkedHashMap<>();
    ids.stream().sorted().forEach(id -> {
      WalletEntity wallet = walletRepository.findLockedById(id)
          .orElseThrow(() -> notFound("Wallet", id));
      result.put(id, wallet);
    });
    return result;
  }

  private void apply(
      TransactionEntity value, BigDecimal factor, Map<UUID, WalletEntity> wallets) {
    BigDecimal amount = value.amount().multiply(factor);
    switch (value.type()) {
      case INCOME -> adjust(wallets, value.targetWalletId(), amount);
      case EXPENSE -> adjust(wallets, value.sourceWalletId(), amount.negate());
      case TRANSFER -> {
        adjust(wallets, value.sourceWalletId(), amount.negate());
        adjust(wallets, value.targetWalletId(), amount);
      }
    }
  }

  private void adjust(Map<UUID, WalletEntity> wallets, UUID id, BigDecimal delta) {
    WalletEntity wallet = wallets.get(id);
    wallet.setBalance(money(wallet.currentBalance().add(delta)), clock.instant());
  }

  private void persistBalances(Map<UUID, WalletEntity> wallets) {
    walletRepository.flush();
  }

  private TransactionEntity transactionFrom(
      UUID id, TransactionRequest request, Instant created, Instant updated) {
    return new TransactionEntity(id, request.type(), money(request.amount()), request.categoryId(),
        request.sourceWalletId(), request.targetWalletId(), request.paymentMethod(),
        cleanNullable(request.comment()), request.operationDate(), created, updated);
  }

  private TransactionEntity requireTransaction(UUID id) {
    return transactionRepository.findById(id)
        .orElseThrow(() -> notFound("Transaction", id));
  }

  private WalletSummary walletSummary(UUID id) {
    if (id == null) return null;
    return walletRepository.findById(id).map(item ->
        new WalletSummary(item.id(), item.name(), item.type(), item.currency())).orElse(null);
  }

  private Set<UUID> walletIds(TransactionEntity value) {
    Set<UUID> ids = new java.util.HashSet<>();
    if (value.sourceWalletId() != null) ids.add(value.sourceWalletId());
    if (value.targetWalletId() != null) ids.add(value.targetWalletId());
    return ids;
  }
}
