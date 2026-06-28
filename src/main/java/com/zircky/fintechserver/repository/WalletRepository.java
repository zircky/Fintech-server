package com.zircky.fintechserver.repository;

import com.zircky.fintechserver.entity.WalletEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WalletRepository extends JpaRepository<WalletEntity, UUID> {
  List<WalletEntity> findAllByOrderByArchivedAscNameAsc();

  List<WalletEntity> findAllByArchivedFalseOrderByArchivedAscNameAsc();

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select wallet from WalletEntity wallet where wallet.id = :id")
  Optional<WalletEntity> findLockedById(@Param("id") UUID id);

  @Query("""
      select (count(transaction) > 0) from TransactionEntity transaction
      where transaction.sourceWalletId = :id or transaction.targetWalletId = :id
      """)
  boolean isUsed(@Param("id") UUID id);
}
