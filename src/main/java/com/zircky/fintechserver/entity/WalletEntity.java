package com.zircky.fintechserver.entity;

import com.zircky.fintechserver.api.ApiModels.WalletType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "wallets")
public class WalletEntity {
  @Id
  private UUID id;
  @Column(nullable = false, length = 100)
  private String name;
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private WalletType type;
  @Column(name = "initial_balance", nullable = false, precision = 19, scale = 2)
  private BigDecimal initialBalance;
  @Column(name = "current_balance", nullable = false, precision = 19, scale = 2)
  private BigDecimal currentBalance;
  @Column(nullable = false, length = 3, columnDefinition = "char(3)")
  private String currency;
  @Column(nullable = false)
  private boolean archived;
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected WalletEntity() {
  }

  public WalletEntity(
      UUID id, String name, WalletType type, BigDecimal initialBalance,
      BigDecimal currentBalance, String currency, boolean archived,
      Instant createdAt, Instant updatedAt) {
    this.id = id;
    this.name = name;
    this.type = type;
    this.initialBalance = initialBalance;
    this.currentBalance = currentBalance;
    this.currency = currency;
    this.archived = archived;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }

  public UUID id() { return id; }
  public String name() { return name; }
  public WalletType type() { return type; }
  public BigDecimal initialBalance() { return initialBalance; }
  public BigDecimal currentBalance() { return currentBalance; }
  public String currency() { return currency; }
  public boolean archived() { return archived; }
  public Instant createdAt() { return createdAt; }
  public Instant updatedAt() { return updatedAt; }

  public void updateDetails(String name, WalletType type, BigDecimal initialBalance, Instant updatedAt) {
    currentBalance = currentBalance.add(initialBalance.subtract(this.initialBalance));
    this.name = name;
    this.type = type;
    this.initialBalance = initialBalance;
    this.updatedAt = updatedAt;
  }

  public void setArchived(boolean archived, Instant updatedAt) {
    this.archived = archived;
    this.updatedAt = updatedAt;
  }

  public void setBalance(BigDecimal balance, Instant updatedAt) {
    currentBalance = balance;
    this.updatedAt = updatedAt;
  }
}
