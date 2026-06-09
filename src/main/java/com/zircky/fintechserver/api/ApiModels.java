package com.zircky.fintechserver.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

public final class ApiModels {
  private ApiModels() {
  }

  public enum WalletType { CASH, CARD, SAVINGS, DEBT, OTHER }
  public enum CategoryType { INCOME, EXPENSE }
  public enum TransactionType { INCOME, EXPENSE, TRANSFER }
  public enum PaymentMethod { CASH, CARD, OTHER }
  public enum Theme { SYSTEM, LIGHT, DARK }

  public record WalletRequest(
      @NotBlank @Size(max = 100) String name,
      @NotNull WalletType type,
      @NotNull BigDecimal initialBalance) {
  }

  public record WalletResponse(
      UUID id, String name, WalletType type, BigDecimal initialBalance,
      BigDecimal currentBalance, String currency, boolean archived,
      Instant createdAt, Instant updatedAt) {
  }

  public record CategoryRequest(
      @NotBlank @Size(max = 100) String name,
      @NotNull CategoryType type,
      @NotBlank @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String color) {
  }

  public record CategoryResponse(
      UUID id, String name, CategoryType type, String color, boolean archived,
      Instant createdAt, Instant updatedAt) {
  }

  public record TransactionRequest(
      @NotNull TransactionType type,
      @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
      UUID categoryId,
      UUID sourceWalletId,
      UUID targetWalletId,
      PaymentMethod paymentMethod,
      @Size(max = 500) String comment,
      @NotNull Instant operationDate) {
  }

  public record TransactionResponse(
      UUID id, TransactionType type, BigDecimal amount,
      CategorySummary category, WalletSummary sourceWallet, WalletSummary targetWallet,
      PaymentMethod paymentMethod, String comment, Instant operationDate,
      Instant createdAt, Instant updatedAt) {
  }

  public record CategorySummary(UUID id, String name, CategoryType type, String color) {
  }

  public record WalletSummary(UUID id, String name, WalletType type, String currency) {
  }

  public record PageResponse<T>(
      List<T> content, int page, int size, long totalElements, int totalPages) {
  }

  public record DashboardResponse(
      BigDecimal totalBalance, List<WalletResponse> wallets,
      BigDecimal expensesToday, BigDecimal expensesWeek, BigDecimal expensesMonth,
      BigDecimal incomeMonth, BigDecimal monthDifference, String currency) {
  }

  public record CategoryTotal(UUID categoryId, String categoryName, String color, BigDecimal amount) {
  }

  public record DailyTotal(LocalDate date, BigDecimal amount) {
  }

  public record MonthlyStatisticsResponse(
      YearMonth month, BigDecimal income, BigDecimal expenses, BigDecimal difference,
      List<CategoryTotal> topExpenseCategories, List<DailyTotal> dailyExpenses,
      BigDecimal cashBalance, String currency) {
  }

  public record SettingsResponse(String currency, Theme theme, String timeZone, Instant updatedAt) {
  }

  public record SettingsRequest(@NotNull Theme theme, @NotBlank String timeZone, String currency) {
  }

  public record BackupDocument(
      int schemaVersion, Instant exportedAt, SettingsResponse settings,
      List<WalletResponse> wallets, List<CategoryResponse> categories,
      List<TransactionResponse> transactions) {
  }
}
