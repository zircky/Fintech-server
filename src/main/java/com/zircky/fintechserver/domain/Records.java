package com.zircky.fintechserver.domain;

import com.zircky.fintechserver.api.ApiModels.CategoryType;
import com.zircky.fintechserver.api.ApiModels.PaymentMethod;
import com.zircky.fintechserver.api.ApiModels.Theme;
import com.zircky.fintechserver.api.ApiModels.TransactionType;
import com.zircky.fintechserver.api.ApiModels.WalletType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class Records {
  private Records() {
  }

  public record Wallet(
      UUID id, String name, WalletType type, BigDecimal initialBalance,
      BigDecimal currentBalance, String currency, boolean archived,
      Instant createdAt, Instant updatedAt) {
  }

  public record Category(
      UUID id, String name, CategoryType type, String color, boolean archived,
      Instant createdAt, Instant updatedAt) {
  }

  public record Transaction(
      UUID id, TransactionType type, BigDecimal amount, UUID categoryId,
      UUID sourceWalletId, UUID targetWalletId, PaymentMethod paymentMethod,
      String comment, Instant operationDate, Instant createdAt, Instant updatedAt) {
  }

  public record Settings(String currency, Theme theme, String timeZone, Instant updatedAt) {
  }
}
