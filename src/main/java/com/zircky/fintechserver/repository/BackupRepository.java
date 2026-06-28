package com.zircky.fintechserver.repository;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

@Repository
public class BackupRepository {
  private final EntityManager entityManager;

  public BackupRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  public void clearAllData() {
    entityManager.createQuery("delete from TransactionEntity").executeUpdate();
    entityManager.createQuery("delete from CategoryEntity").executeUpdate();
    entityManager.createQuery("delete from WalletEntity").executeUpdate();
    entityManager.clear();
  }
}
