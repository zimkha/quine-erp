package com.zim.catalog.domain.event;

import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.shared.domain.DomainEvent;
import com.zim.shared.domain.TenantId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ProductReactivated(
    UUID eventId,
    ProductId productId,
    TenantId tenantId,
    Sku sku,
    Instant occurredAt
) implements DomainEvent {

  public static final String TYPE = "catalog.product-reactivated.v1";

  public ProductReactivated {
    Objects.requireNonNull(eventId);
    Objects.requireNonNull(productId);
    Objects.requireNonNull(tenantId);
    Objects.requireNonNull(sku);
    Objects.requireNonNull(occurredAt);
  }

  @Override
  public String eventType() {
    return TYPE;
  }
}
