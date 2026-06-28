package com.zircky.fintechserver;

import static org.assertj.core.api.Assertions.assertThat;

import com.zircky.fintechserver.repository.CategoryRepository;
import com.zircky.fintechserver.repository.SettingsRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class PostgresSmokeTest {
  @Container
  @ServiceConnection
  static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

  @Autowired
  SettingsRepository settingsRepository;

  @Autowired
  CategoryRepository categoryRepository;

  @Test
  void flywayCreatesSettingsAndDefaultCategories() {
    assertThat(settingsRepository.get().currency()).isEqualTo("RUB");
    assertThat(categoryRepository.findAllByOrderByTypeAscNameAsc()).hasSize(13);
  }
}
