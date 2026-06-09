package com.zircky.fintechserver;

import static org.assertj.core.api.Assertions.assertThat;

import com.zircky.fintechserver.repository.FinanceRepository;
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
  FinanceRepository repository;

  @Test
  void flywayCreatesSettingsAndDefaultCategories() {
    assertThat(repository.settings().currency()).isEqualTo("RUB");
    assertThat(repository.categories(true, null)).hasSize(13);
  }
}
