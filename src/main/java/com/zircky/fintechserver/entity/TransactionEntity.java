package com.zircky.fintechserver.entity;

import com.zircky.fintechserver.api.ApiModels.PaymentMethod;
import com.zircky.fintechserver.api.ApiModels.TransactionType;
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
@Table(name = "transactions")
public class TransactionEntity {
  @Id
  private UUID id;
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private TransactionType type;
  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;
  @Column(name = "category_id")
  private UUID categoryId;
  @Column(name = "source_wallet_id")
  private UUID sourceWalletId;
  @Column(name = "target_wallet_id")
  private UUID targetWalletId;
  @Enumerated(EnumType.STRING)
  @Column(name = "payment_method", length = 20)
  private PaymentMethod paymentMethod;
  @Column(length = 500)
  private String comment;
  @Column(name = "operation_date", nullable = false)
  private Instant operationDate;
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected TransactionEntity() {
  }

  public TransactionEntity(
      UUID id, TransactionType type, BigDecimal amount, UUID categoryId,
      UUID sourceWalletId, UUID targetWalletId, PaymentMethod paymentMethod,
      String comment, Instant operationDate, Instant createdAt, Instant updatedAt) {
    this.id = id;
    this.type = type;
    this.amount = amount;
    this.categoryId = categoryId;
    this.sourceWalletId = sourceWalletId;
    this.targetWalletId = targetWalletId;
    this.paymentMethod = paymentMethod;
    this.comment = comment;
    this.operationDate = operationDate;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }

  public UUID id() { return id; }
  public TransactionType type() { return type; }
  public BigDecimal amount() { return amount; }
  public UUID categoryId() { return categoryId; }
  public UUID sourceWalletId() { return sourceWalletId; }
  public UUID targetWalletId() { return targetWalletId; }
  public PaymentMethod paymentMethod() { return paymentMethod; }
  public String comment() { return comment; }
  public Instant operationDate() { return operationDate; }
  public Instant createdAt() { return createdAt; }
  public Instant updatedAt() { return updatedAt; }

  public void replaceWith(TransactionEntity value) {
    type = value.type;
    amount = value.amount;
    categoryId = value.categoryId;
    sourceWalletId = value.sourceWalletId;
    targetWalletId = value.targetWalletId;
    paymentMethod = value.paymentMethod;
    comment = value.comment;
    operationDate = value.operationDate;
    updatedAt = value.updatedAt;
  }
}
