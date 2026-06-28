package com.zircky.fintechserver.repository;

import com.zircky.fintechserver.api.ApiModels.TransactionType;
import com.zircky.fintechserver.entity.TransactionEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository
    extends JpaRepository<TransactionEntity, UUID>, TransactionRepositoryCustom {
  List<TransactionEntity> findAllByOrderByOperationDateAscIdAsc();

  long countBy();

}
