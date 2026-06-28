package com.zircky.fintechserver.service;

import static com.zircky.fintechserver.service.ServiceSupport.*;

import com.zircky.fintechserver.api.ApiModels.BackupDocument;
import com.zircky.fintechserver.api.ApiModels.CategoryResponse;
import com.zircky.fintechserver.api.ApiModels.TransactionResponse;
import com.zircky.fintechserver.api.ApiModels.WalletResponse;
import com.zircky.fintechserver.entity.CategoryEntity;
import com.zircky.fintechserver.entity.SettingsEntity;
import com.zircky.fintechserver.entity.TransactionEntity;
import com.zircky.fintechserver.entity.WalletEntity;
import com.zircky.fintechserver.repository.BackupRepository;
import com.zircky.fintechserver.repository.CategoryRepository;
import com.zircky.fintechserver.repository.SettingsRepository;
import com.zircky.fintechserver.repository.TransactionRepository;
import com.zircky.fintechserver.repository.WalletRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BackupService {
  private final BackupRepository backupRepository;
  private final WalletRepository walletRepository;
  private final CategoryRepository categoryRepository;
  private final TransactionRepository transactionRepository;
  private final SettingsRepository settingsRepository;
  private final WalletService walletService;
  private final CategoryService categoryService;
  private final SettingsService settingsService;
  private final TransactionService transactionService;
  private final Clock clock;

  @Autowired
  public BackupService(
      BackupRepository backupRepository,
      WalletRepository walletRepository,
      CategoryRepository categoryRepository,
      TransactionRepository transactionRepository,
      SettingsRepository settingsRepository,
      WalletService walletService,
      CategoryService categoryService,
      SettingsService settingsService,
      TransactionService transactionService) {
    this(backupRepository, walletRepository, categoryRepository, transactionRepository,
        settingsRepository, walletService, categoryService, settingsService, transactionService,
        Clock.systemUTC());
  }

  BackupService(
      BackupRepository backupRepository,
      WalletRepository walletRepository,
      CategoryRepository categoryRepository,
      TransactionRepository transactionRepository,
      SettingsRepository settingsRepository,
      WalletService walletService,
      CategoryService categoryService,
      SettingsService settingsService,
      TransactionService transactionService,
      Clock clock) {
    this.backupRepository = backupRepository;
    this.walletRepository = walletRepository;
    this.categoryRepository = categoryRepository;
    this.transactionRepository = transactionRepository;
    this.settingsRepository = settingsRepository;
    this.walletService = walletService;
    this.categoryService = categoryService;
    this.settingsService = settingsService;
    this.transactionService = transactionService;
    this.clock = clock;
  }

  public BackupDocument exportBackup() {
    return new BackupDocument(1, clock.instant(), settingsService.settings(),
        walletService.wallets(true), categoryService.categories(true, null),
        transactionRepository.findAllByOrderByOperationDateAscIdAsc().stream()
            .map(transactionService::response).toList());
  }

  @Transactional
  public void importBackup(BackupDocument backup) {
    validateBackup(backup);
    backupRepository.clearAllData();
    for (CategoryResponse item : backup.categories()) {
      categoryRepository.save(new CategoryEntity(item.id(), clean(item.name()), item.type(),
          item.color(), item.archived(), item.createdAt(), item.updatedAt()));
    }
    for (WalletResponse item : backup.wallets()) {
      var initial = money(item.initialBalance());
      walletRepository.save(new WalletEntity(item.id(), clean(item.name()), item.type(), initial,
          initial, RUB, item.archived(), item.createdAt(), item.updatedAt()));
    }
    for (TransactionResponse item : backup.transactions().stream()
        .sorted(Comparator.comparing(TransactionResponse::operationDate)
            .thenComparing(TransactionResponse::id)).toList()) {
      TransactionEntity value = new TransactionEntity(
          item.id(), item.type(), money(item.amount()),
          item.category() == null ? null : item.category().id(),
          item.sourceWallet() == null ? null : item.sourceWallet().id(),
          item.targetWallet() == null ? null : item.targetWallet().id(),
          item.paymentMethod(), item.comment(), item.operationDate(), item.createdAt(), item.updatedAt());
      transactionService.importTransaction(value);
    }
    SettingsEntity settings = settingsRepository.get();
    settings.update(
        RUB, backup.settings().theme(), backup.settings().timeZone(), clock.instant());
  }

  private void validateBackup(BackupDocument backup) {
    if (backup == null || backup.schemaVersion() != 1) {
      throw badRequest("Unsupported backup schemaVersion");
    }
    Objects.requireNonNull(backup.settings(), "settings");
    Objects.requireNonNull(backup.wallets(), "wallets");
    Objects.requireNonNull(backup.categories(), "categories");
    Objects.requireNonNull(backup.transactions(), "transactions");
    zone(backup.settings().timeZone());
    if (!RUB.equals(backup.settings().currency())) throw badRequest("Only RUB is supported");
  }
}
