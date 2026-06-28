package com.zircky.fintechserver.repository;

import com.zircky.fintechserver.api.ApiModels.TransactionType;
import com.zircky.fintechserver.entity.TransactionEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.Optional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public interface TransactionRepositoryCustom {
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  AtomicTransactionResult createAtomic(TransactionEntity value);

  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  Optional<AtomicTransactionResult> findAtomicResult(UUID id);

  List<TransactionEntity> findFiltered(
      Instant from, Instant to, TransactionType type, UUID categoryId, UUID walletId,
      int limit, int offset, String direction);

  long countFiltered(
      Instant from, Instant to, TransactionType type, UUID categoryId, UUID walletId);
}
