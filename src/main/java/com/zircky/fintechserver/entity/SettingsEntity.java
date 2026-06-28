package com.zircky.fintechserver.entity;

import com.zircky.fintechserver.api.ApiModels.Theme;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "app_settings")
public class SettingsEntity {
  @Id
  private Short id;
  @Column(nullable = false, length = 3, columnDefinition = "char(3)")
  private String currency;
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Theme theme;
  @Column(name = "time_zone", nullable = false, length = 100)
  private String timeZone;
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected SettingsEntity() {
  }

  public SettingsEntity(String currency, Theme theme, String timeZone, Instant updatedAt) {
    id = 1;
    this.currency = currency;
    this.theme = theme;
    this.timeZone = timeZone;
    this.updatedAt = updatedAt;
  }

  public String currency() { return currency; }
  public Theme theme() { return theme; }
  public String timeZone() { return timeZone; }
  public Instant updatedAt() { return updatedAt; }

  public void update(String currency, Theme theme, String timeZone, Instant updatedAt) {
    this.currency = currency;
    this.theme = theme;
    this.timeZone = timeZone;
    this.updatedAt = updatedAt;
  }
}
