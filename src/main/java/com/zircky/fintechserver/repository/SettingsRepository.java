package com.zircky.fintechserver.repository;

import com.zircky.fintechserver.entity.SettingsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettingsRepository extends JpaRepository<SettingsEntity, Short> {
  default SettingsEntity get() {
    return findById((short) 1).orElseThrow();
  }
}
