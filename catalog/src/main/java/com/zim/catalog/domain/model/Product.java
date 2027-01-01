package com.zim.catalog.domain.model;

import com.zim.catalog.domain.event.ProductCreated;
import com.zim.catalog.domain.event.ProductDeactivated;
import com.zim.catalog.domain.event.ProductDetailsUpdated;
import com.zim.catalog.domain.event.ProductReactivated;
import com.zim.catalog.domain.rule.ProductDetailsMustChangeRule;
import com.zim.catalog.domain.rule.ProductMustNotBeAlreadyActiveRule;
import com.zim.catalog.domain.rule.ProductMustNotBeAlreadyInactiveRule;
import com.zim.catalog.domain.rule.ProductVersionMustBeCurrentRule;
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
  private ProductName name;
  private ProductDescription description;
  private UnitOfMeasure unit;
  private ProductStatus status;
  private final Instant createdAt;
  private final long version;

  private Product(
      ProductId id, TenantId tenantId, Sku sku, ProductName name,
      ProductDescription description, UnitOfMeasure unit,
      ProductStatus status, Instant createdAt, long version
  ) {
    this.id = Objects.requireNonNull(id);
    this.tenantId = Objects.requireNonNull(tenantId);
    this.sku = Objects.requireNonNull(sku);
    this.name = Objects.requireNonNull(name);
    this.description = description;
    this.unit = Objects.requireNonNull(unit);
    this.status = Objects.requireNonNull(status);
    this.createdAt = Objects.requireNonNull(createdAt);
    this.version = version;
  }

  public static Product create(
      ProductId id, TenantId tenantId, Sku sku, ProductName name,
      ProductDescription description, UnitOfMeasure unit,
      UUID eventId, Instant createdAt
  ) {
    Product product = new Product(id, tenantId, sku, name, description, unit,
        ProductStatus.ACTIVE, createdAt, 0);
    product.registerEvent(new ProductCreated(
        eventId, id, tenantId, sku, unit, createdAt));
    return product;
  }

  /** Rebuilds a stored product: records no event. */
  public static Product reconstitute(
      ProductId id, TenantId tenantId, Sku sku, ProductName name,
      ProductDescription description, UnitOfMeasure unit,
      ProductStatus status, Instant createdAt, long version
  ) {
    return new Product(
        id, tenantId, sku, name, description, unit, status, createdAt, version);
  }

  /**
   * Replaces name, description and unit. An inactive product may be corrected.
   * The version is checked first: it is the one the caller read.
   */
  public void changeDetails(
      long expectedVersion, ProductName name, ProductDescription description,
      UnitOfMeasure unit, UUID eventId, Instant occurredAt
  ) {
    Objects.requireNonNull(name);
    Objects.requireNonNull(unit);
    checkRule(new ProductVersionMustBeCurrentRule(version, expectedVersion));
    checkRule(new ProductDetailsMustChangeRule(this.name.equals(name)
        && Objects.equals(this.description, description)
        && this.unit == unit));
    this.name = name;
    this.description = description;
    this.unit = unit;
    registerEvent(new ProductDetailsUpdated(
        eventId, id, tenantId, sku, unit, occurredAt));
  }

  public void deactivate(UUID eventId, Instant occurredAt) {
    checkRule(new ProductMustNotBeAlreadyInactiveRule(status));
    status = ProductStatus.INACTIVE;
    registerEvent(new ProductDeactivated(eventId, id, tenantId, sku, occurredAt));
  }

  public void reactivate(UUID eventId, Instant occurredAt) {
    checkRule(new ProductMustNotBeAlreadyActiveRule(status));
    status = ProductStatus.ACTIVE;
    registerEvent(new ProductReactivated(eventId, id, tenantId, sku, occurredAt));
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

  /** The stored version this instance was read at. */
  public long version() {
    return version;
  }
}
