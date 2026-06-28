package com.zircky.fintechserver.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ReportingServiceTest {
  @Test
  void acceptsLocalDateReturnedByHibernateNativeQuery() {
    LocalDate date = LocalDate.of(2026, 6, 13);

    assertThat(ReportingService.localDate(date)).isEqualTo(date);
  }

  @Test
  void acceptsSqlDateReturnedByJdbcDriver() {
    LocalDate date = LocalDate.of(2026, 6, 13);

    assertThat(ReportingService.localDate(java.sql.Date.valueOf(date))).isEqualTo(date);
  }
}
