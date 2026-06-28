package com.zircky.fintechserver.repository;

import com.zircky.fintechserver.entity.AuthSessionEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface AuthSessionRepository extends JpaRepository<AuthSessionEntity, UUID> {
  Optional<AuthSessionEntity> findByTokenHashAndExpiresAtAfter(String tokenHash, Instant now);

  void deleteByTokenHash(String tokenHash);

  void deleteAllByExpiresAtBefore(Instant now);

  @Modifying
  @Transactional
  @Query("delete from AuthSessionEntity s where s.userId = :userId")
  void deleteAllByUserId(UUID userId);
}
