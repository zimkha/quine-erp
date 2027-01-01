package com.zim.customer.domain.model;

import com.zim.customer.domain.event.CustomerCreated;
import com.zim.customer.domain.valueobject.CustomerCode;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.AggregateRoot;
import com.zim.shared.domain.TenantId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A customer of a tenant, known to all its stores. It carries no balance and
 * no activity: those belong to stores and come later.
 */
public final class Customer extends AggregateRoot {

  private final CustomerId id;
  private final TenantId tenantId;
  private final CustomerCode code;
  private final CustomerDetails details;
  private final CustomerStatus status;
  private final Instant createdAt;
  private final ActorId createdBy;
  private final long version;

  private Customer(
      CustomerId id, TenantId tenantId, CustomerCode code,
      CustomerDetails details, CustomerStatus status, Instant createdAt,
      ActorId createdBy, long version
  ) {
    this.id = Objects.requireNonNull(id);
    this.tenantId = Objects.requireNonNull(tenantId);
    this.code = Objects.requireNonNull(code);
    this.details = Objects.requireNonNull(details);
    this.status = Objects.requireNonNull(status);
    this.createdAt = Objects.requireNonNull(createdAt);
    this.createdBy = Objects.requireNonNull(createdBy);
    this.version = version;
  }

  public static Customer create(
      CustomerId id, TenantId tenantId, CustomerCode code,
      CustomerDetails details, ActorId createdBy, UUID eventId,
      Instant createdAt
  ) {
    Customer customer = new Customer(id, tenantId, code, details,
        CustomerStatus.ACTIVE, createdAt, createdBy, 0);
    customer.registerEvent(new CustomerCreated(
        eventId, id, tenantId, code, details.type(), createdAt));
    return customer;
  }

  /** Rebuilds a stored customer: records no event. */
  public static Customer reconstitute(
      CustomerId id, TenantId tenantId, CustomerCode code,
      CustomerDetails details, CustomerStatus status, Instant createdAt,
      ActorId createdBy, long version
  ) {
    return new Customer(
        id, tenantId, code, details, status, createdAt, createdBy, version);
  }

  public CustomerId id() {
    return id;
  }

  public TenantId tenantId() {
    return tenantId;
  }

  public CustomerCode code() {
    return code;
  }

  public CustomerDetails details() {
    return details;
  }

  public CustomerStatus status() {
    return status;
  }

  public Instant createdAt() {
    return createdAt;
  }

  public ActorId createdBy() {
    return createdBy;
  }

  public long version() {
    return version;
  }
}
