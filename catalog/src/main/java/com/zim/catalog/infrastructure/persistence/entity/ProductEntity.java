package com.zim.catalog.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "products", schema = "catalog")
public class ProductEntity {

  @Id
  private UUID id;

  @Column(name = "tenant_id", nullable = false, updatable = false)
  private UUID tenantId;

  @Column(nullable = false, updatable = false)
  private String sku;

  @Column(nullable = false)
  private String name;

  private String description;

  @Column(nullable = false)
  private String unit;

  @Column(nullable = false)
  private String status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  /** Null until inserted, so that saving a new product never merges. */
  @Version
  private Long version;

  protected ProductEntity() {
  }

  public ProductEntity(
      UUID id, UUID tenantId, String sku, String name, String description,
      String unit, String status, Instant createdAt
  ) {
    this.id = id;
    this.tenantId = tenantId;
    this.sku = sku;
    this.name = name;
    this.description = description;
    this.unit = unit;
    this.status = status;
    this.createdAt = createdAt;
  }

  /** What may change after creation. */
  public void apply(String name, String description, String unit, String status) {
    this.name = name;
    this.description = description;
    this.unit = unit;
    this.status = status;
  }

  public Long getVersion() {
    return version;
  }

  public UUID getId() {
    return id;
  }

  public UUID getTenantId() {
    return tenantId;
  }

  public String getSku() {
    return sku;
  }

  public String getName() {
    return name;
  }

  public String getDescription() {
    return description;
  }

  public String getUnit() {
    return unit;
  }

  public String getStatus() {
    return status;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
