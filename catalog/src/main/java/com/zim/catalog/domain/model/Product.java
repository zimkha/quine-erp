package com.zim.catalog.domain.model;

import com.zim.catalog.domain.event.ProductCreated;
import com.zim.catalog.domain.valueobject.ProductDescription;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.shared.domain.AggregateRoot;
import com.zim.shared.domain.TenantId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A reference of a tenant's catalog, common to all its stores. */
public final class Product extends AggregateRoot {

  private final ProductId id;
  private final TenantId tenantId;
  private final Sku sku;
  private final ProductName name;
  private final ProductDescription description;
  private final UnitOfMeasure unit;
  private final ProductStatus status;
  private final Instant createdAt;

  private Product(
      ProductId id, TenantId tenantId, Sku sku, ProductName name,
      ProductDescription description, UnitOfMeasure unit,
      ProductStatus status, Instant createdAt
  ) {
    this.id = Objects.requireNonNull(id);
    this.tenantId = Objects.requireNonNull(tenantId);
    this.sku = Objects.requireNonNull(sku);
    this.name = Objects.requireNonNull(name);
    this.description = description;
    this.unit = Objects.requireNonNull(unit);
    this.status = Objects.requireNonNull(status);
    this.createdAt = Objects.requireNonNull(createdAt);
  }

  public static Product create(
      ProductId id, TenantId tenantId, Sku sku, ProductName name,
      ProductDescription description, UnitOfMeasure unit,
      UUID eventId, Instant createdAt
  ) {
    Product product = new Product(id, tenantId, sku, name, description, unit,
        ProductStatus.ACTIVE, createdAt);
    product.registerEvent(new ProductCreated(
        eventId, id, tenantId, sku, unit, createdAt));
    return product;
  }

  /** Rebuilds a stored product: records no event. */
  public static Product reconstitute(
      ProductId id, TenantId tenantId, Sku sku, ProductName name,
      ProductDescription description, UnitOfMeasure unit,
      ProductStatus status, Instant createdAt
  ) {
    return new Product(
        id, tenantId, sku, name, description, unit, status, createdAt);
  }

  public ProductId id() {
    return id;
  }

  public TenantId tenantId() {
    return tenantId;
  }

  public Sku sku() {
    return sku;
  }

  public ProductName name() {
    return name;
  }

  /** Null when the product has no description. */
  public ProductDescription description() {
    return description;
  }

  public UnitOfMeasure unit() {
    return unit;
  }

  public ProductStatus status() {
    return status;
  }

  public Instant createdAt() {
    return createdAt;
  }
}
