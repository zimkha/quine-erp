package com.zim.supplier.domain.event;

import com.zim.supplier.domain.valueobject.SupplierCode;
import com.zim.supplier.domain.valueobject.SupplierId;
import com.zim.shared.domain.DomainEvent;
import com.zim.shared.domain.TenantId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Carries no personal data. */
public record SupplierCreated(
    UUID eventId,
    SupplierId supplierId,
    TenantId tenantId,
    SupplierCode code,
    Instant occurredAt
) implements DomainEvent {

  public static final String TYPE = "supplier.supplier-created.v1";

  public SupplierCreated {
    Objects.requireNonNull(eventId);
    Objects.requireNonNull(supplierId);
    Objects.requireNonNull(tenantId);
    Objects.requireNonNull(code);
    Objects.requireNonNull(occurredAt);
  }

  @Override
  public String eventType() {
    return TYPE;
  }
}
