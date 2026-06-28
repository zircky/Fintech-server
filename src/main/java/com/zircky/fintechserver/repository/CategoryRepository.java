package com.zircky.fintechserver.repository;

import com.zircky.fintechserver.api.ApiModels.CategoryType;
import com.zircky.fintechserver.entity.CategoryEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<CategoryEntity, UUID> {
  List<CategoryEntity> findAllByOrderByTypeAscNameAsc();

  List<CategoryEntity> findAllByArchivedFalseOrderByTypeAscNameAsc();

  List<CategoryEntity> findAllByTypeOrderByNameAsc(CategoryType type);

  List<CategoryEntity> findAllByTypeAndArchivedFalseOrderByNameAsc(CategoryType type);

  @Query("""
      select (count(transaction) > 0) from TransactionEntity transaction
      where transaction.categoryId = :id
      """)
  boolean isUsed(@Param("id") UUID id);
}
