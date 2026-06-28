package com.zircky.fintechserver.entity;

import com.zircky.fintechserver.api.ApiModels.CategoryType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "categories")
public class CategoryEntity {
  @Id
  private UUID id;
  @Column(nullable = false, length = 100)
  private String name;
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private CategoryType type;
  @Column(nullable = false, length = 7)
  private String color;
  @Column(nullable = false)
  private boolean archived;
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected CategoryEntity() {
  }

  public CategoryEntity(
      UUID id, String name, CategoryType type, String color, boolean archived,
      Instant createdAt, Instant updatedAt) {
    this.id = id;
    this.name = name;
    this.type = type;
    this.color = color;
    this.archived = archived;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }

  public UUID id() { return id; }
  public String name() { return name; }
  public CategoryType type() { return type; }
  public String color() { return color; }
  public boolean archived() { return archived; }
  public Instant createdAt() { return createdAt; }
  public Instant updatedAt() { return updatedAt; }

  public void update(String name, CategoryType type, String color, boolean archived, Instant updatedAt) {
    this.name = name;
    this.type = type;
    this.color = color;
    this.archived = archived;
    this.updatedAt = updatedAt;
  }
}
