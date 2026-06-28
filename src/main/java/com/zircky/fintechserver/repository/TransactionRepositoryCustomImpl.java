package com.zircky.fintechserver.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zircky.fintechserver.api.ApiModels.CategoryType;
import com.zircky.fintechserver.api.ApiModels.PaymentMethod;
import com.zircky.fintechserver.api.ApiModels.TransactionType;
import com.zircky.fintechserver.api.ApiModels.WalletType;
import com.zircky.fintechserver.entity.CategoryEntity;
import com.zircky.fintechserver.entity.TransactionEntity;
import com.zircky.fintechserver.entity.WalletEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Optional;

public class TransactionRepositoryCustomImpl implements TransactionRepositoryCustom {
  private final EntityManager entityManager;
  private final ObjectMapper objectMapper = new ObjectMapper();

  public TransactionRepositoryCustomImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public AtomicTransactionResult createAtomic(TransactionEntity value) {
    Query query = entityManager.createNativeQuery("""
        SELECT public.create_finance_transaction_json(
          CAST(:id AS uuid),
          CAST(:type AS varchar),
          CAST(:amount AS numeric),
          CAST(:category AS uuid),
          CAST(:source AS uuid),
          CAST(:target AS uuid),
          CAST(:payment AS varchar),
          CAST(:comment AS varchar),
          CAST(:operation AS timestamptz),
          CAST(:created AS timestamptz),
          CAST(:updated AS timestamptz))
        """);
    query.setParameter("id", value.id());
    query.setParameter("type", value.type().name());
    query.setParameter("amount", value.amount());
    query.setParameter("category", value.categoryId());
    query.setParameter("source", value.sourceWalletId());
    query.setParameter("target", value.targetWalletId());
    query.setParameter("payment", value.paymentMethod() == null ? null : value.paymentMethod().name());
    query.setParameter("comment", value.comment());
    query.setParameter("operation", value.operationDate());
    query.setParameter("created", value.createdAt());
    query.setParameter("updated", value.updatedAt());
    Object result = query.getSingleResult();
    try {
      return mapResult(objectMapper.readTree(result.toString()));
    } catch (Exception exception) {
      throw new IllegalStateException("Cannot parse atomic transaction result", exception);
    }
  }

  @Override
  public Optional<AtomicTransactionResult> findAtomicResult(UUID id) {
    List<?> rows = entityManager.createNativeQuery("""
        SELECT jsonb_build_object(
          'transactionId', t.id,
          'transactionType', t.type,
          'transactionAmount', t.amount,
          'transactionCategoryId', t.category_id,
          'transactionSourceWalletId', t.source_wallet_id,
          'transactionTargetWalletId', t.target_wallet_id,
          'transactionPaymentMethod', t.payment_method,
          'transactionComment', t.comment,
          'transactionOperationDate', t.operation_date,
          'transactionCreatedAt', t.created_at,
          'transactionUpdatedAt', t.updated_at,
          'categoryName', c.name,
          'categoryType', c.type,
          'categoryColor', c.color,
          'sourceWalletName', sw.name,
          'sourceWalletType', sw.type,
          'sourceWalletCurrency', sw.currency,
          'targetWalletName', tw.name,
          'targetWalletType', tw.type,
          'targetWalletCurrency', tw.currency
        )
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.category_id
        LEFT JOIN wallets sw ON sw.id = t.source_wallet_id
        LEFT JOIN wallets tw ON tw.id = t.target_wallet_id
        WHERE t.id = :id
        """)
        .setParameter("id", id)
        .getResultList();
    if (rows.isEmpty()) return Optional.empty();
    try {
      return Optional.of(mapResult(objectMapper.readTree(rows.getFirst().toString())));
    } catch (Exception exception) {
      throw new IllegalStateException("Cannot parse recovered transaction result", exception);
    }
  }

  @Override
  public List<TransactionEntity> findFiltered(
      Instant from, Instant to, TransactionType type, UUID categoryId, UUID walletId,
      int limit, int offset, String direction) {
    CriteriaBuilder builder = entityManager.getCriteriaBuilder();
    CriteriaQuery<TransactionEntity> query = builder.createQuery(TransactionEntity.class);
    Root<TransactionEntity> root = query.from(TransactionEntity.class);
    query.where(predicates(builder, root, from, to, type, categoryId, walletId));
    boolean ascending = "asc".equalsIgnoreCase(direction);
    Order dateOrder = ascending
        ? builder.asc(root.get("operationDate")) : builder.desc(root.get("operationDate"));
    Order idOrder = ascending ? builder.asc(root.get("id")) : builder.desc(root.get("id"));
    query.orderBy(dateOrder, idOrder);
    return entityManager.createQuery(query)
        .setFirstResult(offset)
        .setMaxResults(limit)
        .getResultList();
  }

  @Override
  public long countFiltered(
      Instant from, Instant to, TransactionType type, UUID categoryId, UUID walletId) {
    CriteriaBuilder builder = entityManager.getCriteriaBuilder();
    CriteriaQuery<Long> query = builder.createQuery(Long.class);
    Root<TransactionEntity> root = query.from(TransactionEntity.class);
    query.select(builder.count(root));
    query.where(predicates(builder, root, from, to, type, categoryId, walletId));
    return entityManager.createQuery(query).getSingleResult();
  }

  private Predicate[] predicates(
      CriteriaBuilder builder,
      Root<TransactionEntity> root,
      Instant from,
      Instant to,
      TransactionType type,
      UUID categoryId,
      UUID walletId) {
    List<Predicate> predicates = new ArrayList<>();
    if (from != null) predicates.add(builder.greaterThanOrEqualTo(root.get("operationDate"), from));
    if (to != null) predicates.add(builder.lessThan(root.get("operationDate"), to));
    if (type != null) predicates.add(builder.equal(root.get("type"), type));
    if (categoryId != null) predicates.add(builder.equal(root.get("categoryId"), categoryId));
    if (walletId != null) {
      predicates.add(builder.or(
          builder.equal(root.get("sourceWalletId"), walletId),
          builder.equal(root.get("targetWalletId"), walletId)));
    }
    return predicates.toArray(Predicate[]::new);
  }

  private AtomicTransactionResult mapResult(JsonNode node) {
    Instant createdAt = instant(node, "transactionCreatedAt");
    Instant updatedAt = instant(node, "transactionUpdatedAt");
    TransactionEntity transaction = new TransactionEntity(
        uuid(node, "transactionId"),
        TransactionType.valueOf(text(node, "transactionType")),
        decimal(node, "transactionAmount"),
        uuid(node, "transactionCategoryId"),
        uuid(node, "transactionSourceWalletId"),
        uuid(node, "transactionTargetWalletId"),
        enumValue(node, "transactionPaymentMethod", PaymentMethod.class),
        text(node, "transactionComment"),
        instant(node, "transactionOperationDate"),
        createdAt,
        updatedAt);
    CategoryEntity category = transaction.categoryId() == null ? null : new CategoryEntity(
        transaction.categoryId(),
        text(node, "categoryName"),
        CategoryType.valueOf(text(node, "categoryType")),
        text(node, "categoryColor"),
        false,
        createdAt,
        updatedAt);
    WalletEntity source = wallet(
        transaction.sourceWalletId(), node, "sourceWallet", createdAt, updatedAt);
    WalletEntity target = wallet(
        transaction.targetWalletId(), node, "targetWallet", createdAt, updatedAt);
    return new AtomicTransactionResult(transaction, category, source, target);
  }

  private WalletEntity wallet(
      UUID id, JsonNode node, String prefix, Instant createdAt, Instant updatedAt) {
    if (id == null) return null;
    return new WalletEntity(
        id,
        text(node, prefix + "Name"),
        WalletType.valueOf(text(node, prefix + "Type")),
        BigDecimal.ZERO.setScale(2),
        BigDecimal.ZERO.setScale(2),
        text(node, prefix + "Currency"),
        false,
        createdAt,
        updatedAt);
  }

  private String text(JsonNode node, String field) {
    JsonNode value = node.get(field);
    return value == null || value.isNull() ? null : value.asText();
  }

  private UUID uuid(JsonNode node, String field) {
    String value = text(node, field);
    return value == null ? null : UUID.fromString(value);
  }

  private BigDecimal decimal(JsonNode node, String field) {
    return node.get(field).decimalValue();
  }

  private Instant instant(JsonNode node, String field) {
    String value = text(node, field);
    return value == null ? null : Instant.parse(value);
  }

  private <E extends Enum<E>> E enumValue(JsonNode node, String field, Class<E> type) {
    String value = text(node, field);
    return value == null ? null : Enum.valueOf(type, value);
  }
}
