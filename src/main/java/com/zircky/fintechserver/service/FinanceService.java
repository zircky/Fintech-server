package com.zircky.fintechserver.service;

import static com.zircky.fintechserver.api.ApiModels.*;

import com.zircky.fintechserver.domain.Records.Category;
import com.zircky.fintechserver.domain.Records.Settings;
import com.zircky.fintechserver.domain.Records.Transaction;
import com.zircky.fintechserver.domain.Records.Wallet;
import com.zircky.fintechserver.error.ApiException;
import com.zircky.fintechserver.repository.FinanceRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FinanceService {
  private static final String RUB = "RUB";
  private final FinanceRepository repository;
  private final Clock clock;

  @Autowired
  public FinanceService(FinanceRepository repository) {
    this(repository, Clock.systemUTC());
  }

  FinanceService(FinanceRepository repository, Clock clock) {
    this.repository = repository;
    this.clock = clock;
  }

  public List<WalletResponse> wallets(boolean includeArchived) {
    return repository.wallets(includeArchived).stream().map(this::walletResponse).toList();
  }

  public WalletResponse createWallet(WalletRequest request) {
    Instant now = clock.instant();
    BigDecimal initial = money(request.initialBalance());
    Wallet wallet = new Wallet(UUID.randomUUID(), clean(request.name()), request.type(), initial,
        initial, RUB, false, now, now);
    return walletResponse(repository.insertWallet(wallet));
  }

  public WalletResponse updateWallet(UUID id, WalletRequest request) {
    BigDecimal initial = money(request.initialBalance());
    Wallet updated = repository.updateWalletDetails(
        id, clean(request.name()), request.type(), initial, clock.instant());
    if (updated == null) throw notFound("Wallet", id);
    return walletResponse(updated);
  }

  public WalletResponse setWalletArchived(UUID id, boolean archived) {
    Wallet updated = repository.setWalletArchived(id, archived, clock.instant());
    if (updated == null) throw notFound("Wallet", id);
    return walletResponse(updated);
  }

  @Transactional
  public void deleteWallet(UUID id) {
    requireWallet(id);
    if (repository.walletUsed(id)) {
      setWalletArchived(id, true);
    } else {
      repository.deleteWallet(id);
    }
  }

  public List<CategoryResponse> categories(boolean includeArchived, CategoryType type) {
    return repository.categories(includeArchived, type).stream().map(this::categoryResponse).toList();
  }

  @Transactional
  public CategoryResponse createCategory(CategoryRequest request) {
    Instant now = clock.instant();
    Category category = new Category(UUID.randomUUID(), clean(request.name()), request.type(),
        request.color().toUpperCase(), false, now, now);
    repository.insertCategory(category);
    return categoryResponse(category);
  }

  @Transactional
  public CategoryResponse updateCategory(UUID id, CategoryRequest request) {
    Category current = requireCategory(id);
    if (repository.categoryUsed(id) && current.type() != request.type()) {
      throw conflict("The type of a category used by transactions cannot be changed");
    }
    Category updated = new Category(id, clean(request.name()), request.type(),
        request.color().toUpperCase(), current.archived(), current.createdAt(), clock.instant());
    repository.updateCategory(updated);
    return categoryResponse(updated);
  }

  @Transactional
  public CategoryResponse setCategoryArchived(UUID id, boolean archived) {
    Category current = requireCategory(id);
    Category updated = new Category(current.id(), current.name(), current.type(), current.color(),
        archived, current.createdAt(), clock.instant());
    repository.updateCategory(updated);
    return categoryResponse(updated);
  }

  @Transactional
  public void deleteCategory(UUID id) {
    requireCategory(id);
    if (repository.categoryUsed(id)) {
      setCategoryArchived(id, true);
    } else {
      repository.deleteCategory(id);
    }
  }

  @Transactional
  public TransactionResponse createTransaction(TransactionRequest request) {
    Transaction value = transactionFrom(UUID.randomUUID(), request, clock.instant(), clock.instant());
    validateTransaction(value, null);
    Map<UUID, Wallet> locked = lockWallets(walletIds(value));
    validateLockedWallets(value, null, locked);
    apply(value, BigDecimal.ONE, locked);
    repository.insertTransaction(value);
    persistBalances(locked);
    return transactionResponse(value);
  }

  public TransactionResponse transaction(UUID id) {
    return transactionResponse(requireTransaction(id));
  }

  @Transactional
  public TransactionResponse updateTransaction(UUID id, TransactionRequest request) {
    Transaction current = requireTransaction(id);
    Transaction updated = transactionFrom(id, request, current.createdAt(), clock.instant());
    validateTransaction(updated, current);
    Set<UUID> ids = new java.util.HashSet<>(walletIds(current));
    ids.addAll(walletIds(updated));
    Map<UUID, Wallet> locked = lockWallets(ids);
    validateLockedWallets(updated, current, locked);
    apply(current, BigDecimal.ONE.negate(), locked);
    apply(updated, BigDecimal.ONE, locked);
    repository.updateTransaction(updated);
    persistBalances(locked);
    return transactionResponse(updated);
  }

  @Transactional
  public void deleteTransaction(UUID id) {
    Transaction current = requireTransaction(id);
    Map<UUID, Wallet> locked = lockWallets(walletIds(current));
    apply(current, BigDecimal.ONE.negate(), locked);
    repository.deleteTransaction(id);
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
    long total = repository.transactionCount(from, to, type, categoryId, walletId);
    List<TransactionResponse> content = repository.transactions(from, to, type, categoryId, walletId,
        size, page * size, direction).stream().map(this::transactionResponse).toList();
    int totalPages = total == 0 ? 0 : (int) ((total + size - 1) / size);
    return new PageResponse<>(content, page, size, total, totalPages);
  }

  public DashboardResponse dashboard() {
    Settings settings = repository.settings();
    ZoneId zone = zone(settings.timeZone());
    ZonedDateTime now = clock.instant().atZone(zone);
    Instant dayStart = now.toLocalDate().atStartOfDay(zone).toInstant();
    Instant weekStart = now.toLocalDate().with(
        TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(zone).toInstant();
    Instant monthStart = YearMonth.from(now).atDay(1).atStartOfDay(zone).toInstant();
    Instant nextMonth = YearMonth.from(now).plusMonths(1).atDay(1).atStartOfDay(zone).toInstant();
    List<WalletResponse> wallets = wallets(false);
    BigDecimal total = wallets.stream().map(WalletResponse::currentBalance)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal today = transactionSum(TransactionType.EXPENSE, dayStart, clock.instant());
    BigDecimal week = transactionSum(TransactionType.EXPENSE, weekStart, clock.instant());
    BigDecimal monthExpense = transactionSum(TransactionType.EXPENSE, monthStart, nextMonth);
    BigDecimal monthIncome = transactionSum(TransactionType.INCOME, monthStart, nextMonth);
    return new DashboardResponse(total, wallets, today, week, monthExpense, monthIncome,
        monthIncome.subtract(monthExpense), settings.currency());
  }

  public MonthlyStatisticsResponse monthly(YearMonth month) {
    Settings settings = repository.settings();
    ZoneId zone = zone(settings.timeZone());
    Instant from = month.atDay(1).atStartOfDay(zone).toInstant();
    Instant to = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant();
    BigDecimal income = transactionSum(TransactionType.INCOME, from, to);
    BigDecimal expense = transactionSum(TransactionType.EXPENSE, from, to);
    List<CategoryTotal> categories = repository.rows("""
        SELECT c.id category_id,c.name category_name,c.color,coalesce(sum(t.amount),0) amount
        FROM transactions t JOIN categories c ON c.id=t.category_id
        WHERE t.type='EXPENSE' AND t.operation_date>=:from AND t.operation_date<:to
        GROUP BY c.id,c.name,c.color ORDER BY amount DESC,c.name LIMIT 10
        """, Map.of("from", sqlTime(from), "to", sqlTime(to))).stream().map(row -> new CategoryTotal(
        (UUID) row.get("category_id"), (String) row.get("category_name"), (String) row.get("color"),
        money((BigDecimal) row.get("amount")))).toList();
    Map<LocalDate, BigDecimal> totals = new HashMap<>();
    repository.rows("""
        SELECT (operation_date AT TIME ZONE :zone)::date operation_day,sum(amount) amount
        FROM transactions WHERE type='EXPENSE' AND operation_date>=:from AND operation_date<:to
        GROUP BY operation_day ORDER BY operation_day
        """, Map.of("zone", settings.timeZone(), "from", sqlTime(from), "to", sqlTime(to))).forEach(row ->
        totals.put(((java.sql.Date) row.get("operation_day")).toLocalDate(),
            money((BigDecimal) row.get("amount"))));
    List<DailyTotal> daily = new ArrayList<>();
    for (int day = 1; day <= month.lengthOfMonth(); day++) {
      LocalDate date = month.atDay(day);
      daily.add(new DailyTotal(date, totals.getOrDefault(date, BigDecimal.ZERO.setScale(2))));
    }
    BigDecimal cash = repository.sum(
        "SELECT coalesce(sum(current_balance),0) FROM wallets WHERE type='CASH' AND archived=false",
        Map.of());
    return new MonthlyStatisticsResponse(month, income, expense, income.subtract(expense),
        categories, daily, cash, settings.currency());
  }

  public SettingsResponse settings() {
    return settingsResponse(repository.settings());
  }

  @Transactional
  public SettingsResponse updateSettings(SettingsRequest request) {
    Settings current = repository.settings();
    String currency = request.currency() == null ? current.currency() : request.currency().toUpperCase();
    if (!RUB.equals(currency)) throw badRequest("Only RUB is supported");
    if (!currency.equals(current.currency())
        && (repository.walletCount() > 0 || repository.transactionCount(null, null, null, null, null) > 0)) {
      throw conflict("Currency cannot be changed while financial data exists");
    }
    ZoneId zone = zone(request.timeZone());
    Settings updated = new Settings(currency, request.theme(), zone.getId(), clock.instant());
    repository.updateSettings(updated);
    return settingsResponse(updated);
  }

  public BackupDocument exportBackup() {
    return new BackupDocument(1, clock.instant(), settings(), wallets(true),
        categories(true, null), repository.allTransactions().stream().map(this::transactionResponse).toList());
  }

  @Transactional
  public void importBackup(BackupDocument backup) {
    if (backup == null || backup.schemaVersion() != 1) {
      throw badRequest("Unsupported backup schemaVersion");
    }
    Objects.requireNonNull(backup.settings(), "settings");
    Objects.requireNonNull(backup.wallets(), "wallets");
    Objects.requireNonNull(backup.categories(), "categories");
    Objects.requireNonNull(backup.transactions(), "transactions");
    zone(backup.settings().timeZone());
    if (!RUB.equals(backup.settings().currency())) throw badRequest("Only RUB is supported");

    repository.clearAllData();
    Instant now = clock.instant();
    for (CategoryResponse item : backup.categories()) {
      repository.insertCategory(new Category(item.id(), clean(item.name()), item.type(),
          item.color(), item.archived(), item.createdAt(), item.updatedAt()));
    }
    for (WalletResponse item : backup.wallets()) {
      BigDecimal initial = money(item.initialBalance());
      repository.insertWallet(new Wallet(item.id(), clean(item.name()), item.type(), initial,
          initial, RUB, item.archived(), item.createdAt(), item.updatedAt()));
    }
    for (TransactionResponse item : backup.transactions().stream()
        .sorted(Comparator.comparing(TransactionResponse::operationDate)
            .thenComparing(TransactionResponse::id)).toList()) {
      Transaction value = new Transaction(item.id(), item.type(), money(item.amount()),
          item.category() == null ? null : item.category().id(),
          item.sourceWallet() == null ? null : item.sourceWallet().id(),
          item.targetWallet() == null ? null : item.targetWallet().id(),
          item.paymentMethod(), item.comment(), item.operationDate(), item.createdAt(), item.updatedAt());
      validateTransaction(value, value);
      Map<UUID, Wallet> locked = lockWallets(walletIds(value));
      validateLockedWallets(value, value, locked);
      apply(value, BigDecimal.ONE, locked);
      repository.insertTransaction(value);
      persistBalances(locked);
    }
    repository.updateSettings(new Settings(RUB, backup.settings().theme(),
        backup.settings().timeZone(), now));
  }

  private void validateTransaction(Transaction value, Transaction existing) {
    if (value.amount().signum() <= 0) throw badRequest("amount must be positive");
    switch (value.type()) {
      case INCOME -> {
        requireShape(value.categoryId() != null && value.sourceWalletId() == null
            && value.targetWalletId() != null && value.paymentMethod() != null,
            "Income requires category, targetWalletId and paymentMethod");
        requireCategoryType(value.categoryId(), CategoryType.INCOME, existing);
      }
      case EXPENSE -> {
        requireShape(value.categoryId() != null && value.sourceWalletId() != null
            && value.targetWalletId() == null && value.paymentMethod() != null,
            "Expense requires category, sourceWalletId and paymentMethod");
        requireCategoryType(value.categoryId(), CategoryType.EXPENSE, existing);
      }
      case TRANSFER -> requireShape(value.categoryId() == null && value.sourceWalletId() != null
              && value.targetWalletId() != null
              && !value.sourceWalletId().equals(value.targetWalletId())
              && value.paymentMethod() == null,
          "Transfer requires different source and target wallets without category or paymentMethod");
    }
  }

  private void validateLockedWallets(
      Transaction value, Transaction existing, Map<UUID, Wallet> locked) {
    for (UUID walletId : walletIds(value)) {
      Wallet wallet = locked.get(walletId);
      boolean alreadyUsed = existing != null && walletIds(existing).contains(walletId);
      if (wallet.archived() && !alreadyUsed) throw conflict("Archived wallets cannot be used");
    }
  }

  private void requireCategoryType(UUID id, CategoryType type, Transaction existing) {
    Category category = requireCategory(id);
    if (category.type() != type) throw badRequest("Category type must be " + type);
    boolean alreadyUsed = existing != null && Objects.equals(existing.categoryId(), id);
    if (category.archived() && !alreadyUsed) throw conflict("Archived categories cannot be used");
  }

  private void requireShape(boolean valid, String message) {
    if (!valid) throw badRequest(message);
  }

  private Map<UUID, Wallet> lockWallets(Set<UUID> ids) {
    Map<UUID, Wallet> result = new LinkedHashMap<>();
    ids.stream().sorted().forEach(id -> {
      Wallet wallet = repository.lockWallet(id);
      if (wallet == null) throw notFound("Wallet", id);
      result.put(id, wallet);
    });
    return result;
  }

  private void apply(Transaction value, BigDecimal factor, Map<UUID, Wallet> wallets) {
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

  private void adjust(Map<UUID, Wallet> wallets, UUID id, BigDecimal delta) {
    wallets.compute(id, (k, wallet) -> new Wallet(wallet.id(), wallet.name(), wallet.type(), wallet.initialBalance(),
        money(wallet.currentBalance().add(delta)), wallet.currency(), wallet.archived(),
        wallet.createdAt(), clock.instant()));
  }

  private void persistBalances(Map<UUID, Wallet> wallets) {
    wallets.values().forEach(wallet ->
        repository.updateBalance(wallet.id(), wallet.currentBalance(), wallet.updatedAt()));
  }

  private BigDecimal transactionSum(TransactionType type, Instant from, Instant to) {
    return money(repository.sum("""
        SELECT coalesce(sum(amount),0) FROM transactions
        WHERE type=:type AND operation_date>=:from AND operation_date<:to
        """, Map.of("type", type.name(), "from", sqlTime(from), "to", sqlTime(to))));
  }

  private Transaction transactionFrom(UUID id, TransactionRequest request, Instant created, Instant updated) {
    return new Transaction(id, request.type(), money(request.amount()), request.categoryId(),
        request.sourceWalletId(), request.targetWalletId(), request.paymentMethod(),
        cleanNullable(request.comment()), request.operationDate(), created, updated);
  }

  private Wallet requireWallet(UUID id) {
    return repository.wallet(id).orElseThrow(() -> notFound("Wallet", id));
  }

  private Wallet requireLockedWallet(UUID id) {
    Wallet wallet = repository.lockWallet(id);
    if (wallet == null) throw notFound("Wallet", id);
    return wallet;
  }

  private Category requireCategory(UUID id) {
    return repository.category(id).orElseThrow(() -> notFound("Category", id));
  }

  private Transaction requireTransaction(UUID id) {
    return repository.transaction(id).orElseThrow(() -> notFound("Transaction", id));
  }

  private WalletResponse walletResponse(Wallet value) {
    return new WalletResponse(value.id(), value.name(), value.type(), value.initialBalance(),
        value.currentBalance(), value.currency(), value.archived(), value.createdAt(), value.updatedAt());
  }

  private CategoryResponse categoryResponse(Category value) {
    return new CategoryResponse(value.id(), value.name(), value.type(), value.color(),
        value.archived(), value.createdAt(), value.updatedAt());
  }

  private TransactionResponse transactionResponse(Transaction value) {
    CategorySummary category = value.categoryId() == null ? null : repository.category(value.categoryId())
        .map(item -> new CategorySummary(item.id(), item.name(), item.type(), item.color())).orElse(null);
    WalletSummary source = walletSummary(value.sourceWalletId());
    WalletSummary target = walletSummary(value.targetWalletId());
    return new TransactionResponse(value.id(), value.type(), value.amount(), category, source, target,
        value.paymentMethod(), value.comment(), value.operationDate(), value.createdAt(), value.updatedAt());
  }

  private WalletSummary walletSummary(UUID id) {
    if (id == null) return null;
    return repository.wallet(id).map(item ->
        new WalletSummary(item.id(), item.name(), item.type(), item.currency())).orElse(null);
  }

  private SettingsResponse settingsResponse(Settings value) {
    return new SettingsResponse(value.currency(), value.theme(), value.timeZone(), value.updatedAt());
  }

  private Set<UUID> walletIds(Transaction value) {
    java.util.HashSet<UUID> ids = new java.util.HashSet<>();
    if (value.sourceWalletId() != null) ids.add(value.sourceWalletId());
    if (value.targetWalletId() != null) ids.add(value.targetWalletId());
    return ids;
  }

  private BigDecimal money(BigDecimal value) {
    if (value == null) throw badRequest("Money value is required");
    try {
      return value.setScale(2, RoundingMode.UNNECESSARY);
    } catch (ArithmeticException exception) {
      throw badRequest("Money values support at most two decimal places");
    }
  }

  private String clean(String value) {
    String result = value == null ? "" : value.trim();
    if (result.isEmpty()) throw badRequest("Name must not be blank");
    return result;
  }

  private String cleanNullable(String value) {
    if (value == null) return null;
    String result = value.trim();
    return result.isEmpty() ? null : result;
  }

  private ZoneId zone(String value) {
    try {
      return ZoneId.of(value);
    } catch (Exception exception) {
      throw badRequest("Unknown time zone: " + value);
    }
  }

  private OffsetDateTime sqlTime(Instant value) {
    return value.atOffset(ZoneOffset.UTC);
  }

  private ApiException badRequest(String message) {
    return new ApiException(HttpStatus.BAD_REQUEST, message);
  }

  private ApiException conflict(String message) {
    return new ApiException(HttpStatus.CONFLICT, message);
  }

  private ApiException notFound(String entity, UUID id) {
    return new ApiException(HttpStatus.NOT_FOUND, entity + " " + id + " was not found");
  }
}
