package com.zircky.fintechserver.repository;

import com.zircky.fintechserver.api.ApiModels.CategoryType;
import com.zircky.fintechserver.api.ApiModels.PaymentMethod;
import com.zircky.fintechserver.api.ApiModels.Theme;
import com.zircky.fintechserver.api.ApiModels.TransactionType;
import com.zircky.fintechserver.api.ApiModels.WalletType;
import com.zircky.fintechserver.domain.Records.Category;
import com.zircky.fintechserver.domain.Records.Settings;
import com.zircky.fintechserver.domain.Records.Transaction;
import com.zircky.fintechserver.domain.Records.Wallet;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class FinanceRepository {
  private final NamedParameterJdbcTemplate jdbc;

  public FinanceRepository(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public List<Wallet> wallets(boolean includeArchived) {
    String sql = "SELECT * FROM wallets " + (includeArchived ? "" : "WHERE archived = false ")
        + "ORDER BY archived, name";
    return jdbc.query(sql, Map.of(), walletMapper());
  }

  public Optional<Wallet> wallet(UUID id) {
    return one("SELECT * FROM wallets WHERE id=:id", Map.of("id", id), walletMapper());
  }

  public Wallet lockWallet(UUID id) {
    return one("SELECT * FROM wallets WHERE id=:id FOR UPDATE", Map.of("id", id), walletMapper())
        .orElse(null);
  }

  public Wallet insertWallet(Wallet value) {
    return jdbc.queryForObject("""
        INSERT INTO wallets(id,name,type,initial_balance,current_balance,currency,archived,created_at,updated_at)
        VALUES (:id,:name,:type,:initial,:current,:currency,:archived,:created,:updated)
        RETURNING *
        """, walletParams(value), walletMapper());
  }

  public Wallet updateWallet(Wallet value) {
    MapSqlParameterSource params = walletParams(value);
    return jdbc.queryForObject("""
        UPDATE wallets SET name=:name,type=:type,initial_balance=:initial,
        current_balance=:current,currency=:currency,archived=:archived,updated_at=:updated
        WHERE id=:id
        RETURNING *
        """, params, walletMapper());
  }

  public Wallet updateWalletDetails(
      UUID id, String name, WalletType type, BigDecimal initialBalance, Instant updatedAt) {
    return jdbc.query("""
        UPDATE wallets
        SET name=:name,
            type=:type,
            current_balance=current_balance + (:initial - initial_balance),
            initial_balance=:initial,
            updated_at=:updated
        WHERE id=:id
        RETURNING *
        """, new MapSqlParameterSource()
        .addValue("id", id)
        .addValue("name", name)
        .addValue("type", type.name())
        .addValue("initial", initialBalance)
        .addValue("updated", sqlTime(updatedAt)), walletMapper()).stream().findFirst().orElse(null);
  }

  public Wallet setWalletArchived(UUID id, boolean archived, Instant updatedAt) {
    return jdbc.query("""
        UPDATE wallets SET archived=:archived,updated_at=:updated
        WHERE id=:id
        RETURNING *
        """, new MapSqlParameterSource()
        .addValue("id", id)
        .addValue("archived", archived)
        .addValue("updated", sqlTime(updatedAt)), walletMapper()).stream().findFirst().orElse(null);
  }

  public void updateBalance(UUID id, BigDecimal balance, Instant updatedAt) {
    jdbc.update("UPDATE wallets SET current_balance=:balance,updated_at=:updated WHERE id=:id",
        Map.of("id", id, "balance", balance, "updated", sqlTime(updatedAt)));
  }

  public void deleteWallet(UUID id) {
    jdbc.update("DELETE FROM wallets WHERE id=:id", Map.of("id", id));
  }

  public boolean walletUsed(UUID id) {
    return count("""
        SELECT count(*) FROM transactions
        WHERE source_wallet_id=:id OR target_wallet_id=:id
        """, Map.of("id", id)) > 0;
  }

  public List<Category> categories(boolean includeArchived, CategoryType type) {
    StringBuilder sql = new StringBuilder("SELECT * FROM categories WHERE 1=1 ");
    Map<String, Object> params = new HashMap<>();
    if (!includeArchived) sql.append("AND archived=false ");
    if (type != null) {
      sql.append("AND type=:type ");
      params.put("type", type.name());
    }
    sql.append("ORDER BY type,name");
    return jdbc.query(sql.toString(), params, categoryMapper());
  }

  public Optional<Category> category(UUID id) {
    return one("SELECT * FROM categories WHERE id=:id", Map.of("id", id), categoryMapper());
  }

  public void insertCategory(Category value) {
    jdbc.update("""
        INSERT INTO categories(id,name,type,color,archived,created_at,updated_at)
        VALUES (:id,:name,:type,:color,:archived,:created,:updated)
        """, categoryParams(value));
  }

  public void updateCategory(Category value) {
    jdbc.update("""
        UPDATE categories SET name=:name,type=:type,color=:color,archived=:archived,updated_at=:updated
        WHERE id=:id
        """, categoryParams(value));
  }

  public void deleteCategory(UUID id) {
    jdbc.update("DELETE FROM categories WHERE id=:id", Map.of("id", id));
  }

  public boolean categoryUsed(UUID id) {
    return count("SELECT count(*) FROM transactions WHERE category_id=:id", Map.of("id", id)) > 0;
  }

  public Optional<Transaction> transaction(UUID id) {
    return one("SELECT * FROM transactions WHERE id=:id", Map.of("id", id), transactionMapper());
  }

  public void insertTransaction(Transaction value) {
    jdbc.update("""
        INSERT INTO transactions(id,type,amount,category_id,source_wallet_id,target_wallet_id,
          payment_method,comment,operation_date,created_at,updated_at)
        VALUES (:id,:type,:amount,:category,:source,:target,:payment,:comment,:operation,:created,:updated)
        """, transactionParams(value));
  }

  public void updateTransaction(Transaction value) {
    jdbc.update("""
        UPDATE transactions SET type=:type,amount=:amount,category_id=:category,
          source_wallet_id=:source,target_wallet_id=:target,payment_method=:payment,
          comment=:comment,operation_date=:operation,updated_at=:updated WHERE id=:id
        """, transactionParams(value));
  }

  public void deleteTransaction(UUID id) {
    jdbc.update("DELETE FROM transactions WHERE id=:id", Map.of("id", id));
  }

  public List<Transaction> transactions(
      Instant from, Instant to, TransactionType type, UUID categoryId, UUID walletId,
      int limit, int offset, String direction) {
    Query query = transactionFilter(from, to, type, categoryId, walletId);
    query.sql.append(" ORDER BY operation_date ").append("asc".equalsIgnoreCase(direction) ? "ASC" : "DESC")
        .append(", id ").append("asc".equalsIgnoreCase(direction) ? "ASC" : "DESC")
        .append(" LIMIT :limit OFFSET :offset");
    query.params.put("limit", limit);
    query.params.put("offset", offset);
    return jdbc.query(query.sql.toString(), query.params, transactionMapper());
  }

  public long transactionCount(
      Instant from, Instant to, TransactionType type, UUID categoryId, UUID walletId) {
    Query query = transactionFilter(from, to, type, categoryId, walletId);
    query.sql.replace(0, "SELECT * FROM transactions".length(), "SELECT count(*) FROM transactions");
    return count(query.sql.toString(), query.params);
  }

  public List<Transaction> allTransactions() {
    return jdbc.query("SELECT * FROM transactions ORDER BY operation_date,id", Map.of(), transactionMapper());
  }

  public Settings settings() {
    return jdbc.queryForObject("SELECT * FROM app_settings WHERE id=1", Map.of(), (rs, row) ->
        new Settings(rs.getString("currency"), Theme.valueOf(rs.getString("theme")),
            rs.getString("time_zone"), instant(rs, "updated_at")));
  }

  public void updateSettings(Settings settings) {
    jdbc.update("""
        UPDATE app_settings SET currency=:currency,theme=:theme,time_zone=:zone,updated_at=:updated
        WHERE id=1
        """, Map.of("currency", settings.currency(), "theme", settings.theme().name(),
        "zone", settings.timeZone(), "updated", sqlTime(settings.updatedAt())));
  }

  public long walletCount() {
    return count("SELECT count(*) FROM wallets", Map.of());
  }

  public BigDecimal sum(String sql, Map<String, ?> params) {
    BigDecimal value = jdbc.queryForObject(sql, params, BigDecimal.class);
    return value == null ? BigDecimal.ZERO : value;
  }

  public List<Map<String, Object>> rows(String sql, Map<String, ?> params) {
    return jdbc.queryForList(sql, params);
  }

  public void clearAllData() {
    jdbc.update("DELETE FROM transactions", Map.of());
    jdbc.update("DELETE FROM categories", Map.of());
    jdbc.update("DELETE FROM wallets", Map.of());
  }

  private Query transactionFilter(
      Instant from, Instant to, TransactionType type, UUID categoryId, UUID walletId) {
    StringBuilder sql = new StringBuilder("SELECT * FROM transactions WHERE 1=1");
    Map<String, Object> params = new HashMap<>();
    if (from != null) {
      sql.append(" AND operation_date>=:from");
      params.put("from", sqlTime(from));
    }
    if (to != null) {
      sql.append(" AND operation_date<:to");
      params.put("to", sqlTime(to));
    }
    if (type != null) {
      sql.append(" AND type=:type");
      params.put("type", type.name());
    }
    if (categoryId != null) {
      sql.append(" AND category_id=:category");
      params.put("category", categoryId);
    }
    if (walletId != null) {
      sql.append(" AND (source_wallet_id=:wallet OR target_wallet_id=:wallet)");
      params.put("wallet", walletId);
    }
    return new Query(sql, params);
  }

  private MapSqlParameterSource walletParams(Wallet value) {
    return new MapSqlParameterSource()
        .addValue("id", value.id()).addValue("name", value.name())
        .addValue("type", value.type().name()).addValue("initial", value.initialBalance())
        .addValue("current", value.currentBalance()).addValue("currency", value.currency())
        .addValue("archived", value.archived()).addValue("created", sqlTime(value.createdAt()))
        .addValue("updated", sqlTime(value.updatedAt()));
  }

  private MapSqlParameterSource categoryParams(Category value) {
    return new MapSqlParameterSource()
        .addValue("id", value.id()).addValue("name", value.name())
        .addValue("type", value.type().name()).addValue("color", value.color())
        .addValue("archived", value.archived()).addValue("created", sqlTime(value.createdAt()))
        .addValue("updated", sqlTime(value.updatedAt()));
  }

  private MapSqlParameterSource transactionParams(Transaction value) {
    return new MapSqlParameterSource()
        .addValue("id", value.id()).addValue("type", value.type().name())
        .addValue("amount", value.amount()).addValue("category", value.categoryId())
        .addValue("source", value.sourceWalletId()).addValue("target", value.targetWalletId())
        .addValue("payment", value.paymentMethod() == null ? null : value.paymentMethod().name())
        .addValue("comment", value.comment()).addValue("operation", sqlTime(value.operationDate()))
        .addValue("created", sqlTime(value.createdAt())).addValue("updated", sqlTime(value.updatedAt()));
  }

  private RowMapper<Wallet> walletMapper() {
    return (rs, row) -> new Wallet(rs.getObject("id", UUID.class), rs.getString("name"),
        WalletType.valueOf(rs.getString("type")), rs.getBigDecimal("initial_balance"),
        rs.getBigDecimal("current_balance"), rs.getString("currency"), rs.getBoolean("archived"),
        instant(rs, "created_at"), instant(rs, "updated_at"));
  }

  private RowMapper<Category> categoryMapper() {
    return (rs, row) -> new Category(rs.getObject("id", UUID.class), rs.getString("name"),
        CategoryType.valueOf(rs.getString("type")), rs.getString("color"), rs.getBoolean("archived"),
        instant(rs, "created_at"), instant(rs, "updated_at"));
  }

  private RowMapper<Transaction> transactionMapper() {
    return (rs, row) -> new Transaction(rs.getObject("id", UUID.class),
        TransactionType.valueOf(rs.getString("type")), rs.getBigDecimal("amount"),
        rs.getObject("category_id", UUID.class), rs.getObject("source_wallet_id", UUID.class),
        rs.getObject("target_wallet_id", UUID.class),
        rs.getString("payment_method") == null ? null : PaymentMethod.valueOf(rs.getString("payment_method")),
        rs.getString("comment"), instant(rs, "operation_date"), instant(rs, "created_at"),
        instant(rs, "updated_at"));
  }

  private <T> Optional<T> one(String sql, Map<String, ?> params, RowMapper<T> mapper) {
    List<T> rows = jdbc.query(sql, params, mapper);
    return rows.stream().findFirst();
  }

  private long count(String sql, Map<String, ?> params) {
    Long value = jdbc.queryForObject(sql, params, Long.class);
    return value == null ? 0 : value;
  }

  private Instant instant(ResultSet rs, String column) throws SQLException {
    return rs.getTimestamp(column).toInstant();
  }

  private OffsetDateTime sqlTime(Instant value) {
    return value.atOffset(ZoneOffset.UTC);
  }

  private record Query(StringBuilder sql, Map<String, Object> params) {
  }
}
