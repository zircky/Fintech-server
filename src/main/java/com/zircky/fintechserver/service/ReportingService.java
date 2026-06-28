package com.zircky.fintechserver.service;

import static com.zircky.fintechserver.api.ApiModels.*;
import static com.zircky.fintechserver.service.ServiceSupport.money;
import static com.zircky.fintechserver.service.ServiceSupport.zone;

import com.zircky.fintechserver.entity.SettingsEntity;
import com.zircky.fintechserver.repository.ReportingRepository;
import com.zircky.fintechserver.repository.SettingsRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ReportingService {
  private final ReportingRepository reportingRepository;
  private final SettingsRepository settingsRepository;
  private final WalletService walletService;
  private final Clock clock;

  @Autowired
  public ReportingService(
      ReportingRepository reportingRepository,
      SettingsRepository settingsRepository,
      WalletService walletService) {
    this(reportingRepository, settingsRepository, walletService, Clock.systemUTC());
  }

  ReportingService(
      ReportingRepository reportingRepository,
      SettingsRepository settingsRepository,
      WalletService walletService,
      Clock clock) {
    this.reportingRepository = reportingRepository;
    this.settingsRepository = settingsRepository;
    this.walletService = walletService;
    this.clock = clock;
  }

  public DashboardResponse dashboard() {
    SettingsEntity settings = settingsRepository.get();
    var timeZone = zone(settings.timeZone());
    ZonedDateTime now = clock.instant().atZone(timeZone);
    Instant dayStart = now.toLocalDate().atStartOfDay(timeZone).toInstant();
    Instant weekStart = now.toLocalDate()
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .atStartOfDay(timeZone).toInstant();
    Instant monthStart = YearMonth.from(now).atDay(1).atStartOfDay(timeZone).toInstant();
    Instant nextMonth = YearMonth.from(now).plusMonths(1)
        .atDay(1).atStartOfDay(timeZone).toInstant();
    var wallets = walletService.wallets(false);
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
    SettingsEntity settings = settingsRepository.get();
    var timeZone = zone(settings.timeZone());
    Instant from = month.atDay(1).atStartOfDay(timeZone).toInstant();
    Instant to = month.plusMonths(1).atDay(1).atStartOfDay(timeZone).toInstant();
    BigDecimal income = transactionSum(TransactionType.INCOME, from, to);
    BigDecimal expense = transactionSum(TransactionType.EXPENSE, from, to);
    var categories = reportingRepository.topExpenseCategories(from, to).stream()
        .map(row -> new CategoryTotal(
            (UUID) row[0], (String) row[1], (String) row[2], money((BigDecimal) row[3])))
        .toList();
    Map<LocalDate, BigDecimal> totals = new HashMap<>();
    reportingRepository.dailyExpenseTotals(from, to, settings.timeZone()).forEach(row ->
        totals.put(localDate(row[0]), money((BigDecimal) row[1])));
    var daily = new ArrayList<DailyTotal>();
    for (int day = 1; day <= month.lengthOfMonth(); day++) {
      LocalDate date = month.atDay(day);
      daily.add(new DailyTotal(date, totals.getOrDefault(date, BigDecimal.ZERO.setScale(2))));
    }
    BigDecimal cash = reportingRepository.activeCashBalance();
    return new MonthlyStatisticsResponse(month, income, expense, income.subtract(expense),
        categories, daily, cash, settings.currency());
  }

  private BigDecimal transactionSum(TransactionType type, Instant from, Instant to) {
    return money(reportingRepository.transactionSum(type, from, to));
  }

  static LocalDate localDate(Object value) {
    if (value instanceof LocalDate date) return date;
    if (value instanceof java.sql.Date date) return date.toLocalDate();
    throw new IllegalArgumentException("Unsupported database date value: " + value);
  }
}
