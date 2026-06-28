package com.zircky.fintechserver.repository;

import com.zircky.fintechserver.api.ApiModels.TransactionType;
import com.zircky.fintechserver.api.ApiModels.WalletType;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class ReportingRepository {
  private final EntityManager entityManager;

  public ReportingRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  public BigDecimal transactionSum(TransactionType type, Instant from, Instant to) {
    BigDecimal value = entityManager.createQuery("""
        select sum(transaction.amount) from TransactionEntity transaction
        where transaction.type = :type
          and transaction.operationDate >= :from
          and transaction.operationDate < :to
        """, BigDecimal.class)
        .setParameter("type", type)
        .setParameter("from", from)
        .setParameter("to", to)
        .getSingleResult();
    return value == null ? BigDecimal.ZERO : value;
  }

  @SuppressWarnings("unchecked")
  public List<Object[]> topExpenseCategories(Instant from, Instant to) {
    return entityManager.createNativeQuery("""
        SELECT c.id,c.name,c.color,coalesce(sum(t.amount),0)
        FROM transactions t JOIN categories c ON c.id=t.category_id
        WHERE t.type='EXPENSE' AND t.operation_date>=:from AND t.operation_date<:to
        GROUP BY c.id,c.name,c.color ORDER BY coalesce(sum(t.amount),0) DESC,c.name LIMIT 10
        """)
        .setParameter("from", from)
        .setParameter("to", to)
        .getResultList();
  }

  @SuppressWarnings("unchecked")
  public List<Object[]> dailyExpenseTotals(Instant from, Instant to, String timeZone) {
    return entityManager.createNativeQuery("""
        SELECT (operation_date AT TIME ZONE :zone)::date,sum(amount)
        FROM transactions WHERE type='EXPENSE' AND operation_date>=:from AND operation_date<:to
        GROUP BY 1 ORDER BY 1
        """)
        .setParameter("zone", timeZone)
        .setParameter("from", from)
        .setParameter("to", to)
        .getResultList();
  }

  public BigDecimal activeCashBalance() {
    BigDecimal value = entityManager.createQuery("""
        select sum(wallet.currentBalance) from WalletEntity wallet
        where wallet.type = :type
          and wallet.archived = false
        """, BigDecimal.class)
        .setParameter("type", WalletType.CASH)
        .getSingleResult();
    return value == null ? BigDecimal.ZERO : value;
  }
}
