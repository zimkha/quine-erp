package com.zim.catalog.domain.event;

import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.shared.domain.DomainEvent;
import com.zim.shared.domain.TenantId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ProductDetailsUpdated(
    UUID eventId,
    ProductId productId,
    TenantId tenantId,
    Sku sku,
    UnitOfMeasure unit,
    Instant occurredAt
) implements DomainEvent {

  public static final String TYPE = "catalog.product-details-updated.v1";

  public ProductDetailsUpdated {
    Objects.requireNonNull(eventId);
    Objects.requireNonNull(productId);
    Objects.requireNonNull(tenantId);
    Objects.requireNonNull(sku);
    Objects.requireNonNull(unit);
    Objects.requireNonNull(occurredAt);
  }

  @Override
  public String eventType() {
    return TYPE;
  }
}
