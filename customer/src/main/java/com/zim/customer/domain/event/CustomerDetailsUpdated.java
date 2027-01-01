package com.zim.customer.domain.event;

import com.zim.customer.domain.model.CustomerType;
import com.zim.customer.domain.valueobject.CustomerCode;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.shared.domain.DomainEvent;
import com.zim.shared.domain.TenantId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Carries no personal data. */
public record CustomerDetailsUpdated(
    UUID eventId,
    CustomerId customerId,
    TenantId tenantId,
    CustomerCode code,
    CustomerType type,
    Instant occurredAt
) implements DomainEvent {

  public static final String TYPE = "customer.customer-details-updated.v1";

  public CustomerDetailsUpdated {
    Objects.requireNonNull(eventId);
    Objects.requireNonNull(customerId);
    Objects.requireNonNull(tenantId);
    Objects.requireNonNull(code);
    Objects.requireNonNull(type);
    Objects.requireNonNull(occurredAt);
  }

  @Override
  public String eventType() {
    return TYPE;
  }
}
