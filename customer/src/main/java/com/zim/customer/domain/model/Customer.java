package com.zim.customer.domain.model;

import com.zim.customer.domain.event.CustomerCreated;
import com.zim.customer.domain.event.CustomerDeactivated;
import com.zim.customer.domain.event.CustomerDetailsUpdated;
import com.zim.customer.domain.event.CustomerReactivated;
import com.zim.customer.domain.rule.CustomerDetailsMustChangeRule;
import com.zim.customer.domain.rule.CustomerMustNotBeAlreadyActiveRule;
import com.zim.customer.domain.rule.CustomerMustNotBeAlreadyInactiveRule;
import com.zim.customer.domain.rule.CustomerVersionMustBeCurrentRule;
import com.zim.customer.domain.valueobject.CustomerCode;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.AggregateRoot;
import com.zim.shared.domain.BusinessRule;
import com.zim.shared.domain.BusinessRuleViolationException;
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
  private CustomerDetails details;
  private CustomerStatus status;
  private final Instant createdAt;
  private final ActorId createdBy;
  private final long version;
  /** Null until the customer is changed for the first time. */
  private LastChange lastChange;

  private Customer(
      CustomerId id, TenantId tenantId, CustomerCode code,
      CustomerDetails details, CustomerStatus status, Instant createdAt,
      ActorId createdBy, LastChange lastChange, long version
  ) {
    this.id = Objects.requireNonNull(id);
    this.tenantId = Objects.requireNonNull(tenantId);
    this.code = Objects.requireNonNull(code);
    this.details = Objects.requireNonNull(details);
    this.status = Objects.requireNonNull(status);
    this.createdAt = Objects.requireNonNull(createdAt);
    this.createdBy = Objects.requireNonNull(createdBy);
    this.lastChange = lastChange;
    this.version = version;
  }

  public static Customer create(
      CustomerId id, TenantId tenantId, CustomerCode code,
      CustomerDetails details, ActorId createdBy, UUID eventId,
      Instant createdAt
  ) {
    Customer customer = new Customer(id, tenantId, code, details,
        CustomerStatus.ACTIVE, createdAt, createdBy, null, 0);
    customer.registerEvent(new CustomerCreated(
        eventId, id, tenantId, code, details.type(), createdAt));
    return customer;
  }

  /** Rebuilds a stored customer: records no event. */
  public static Customer reconstitute(
      CustomerId id, TenantId tenantId, CustomerCode code,
      CustomerDetails details, CustomerStatus status, Instant createdAt,
      ActorId createdBy, LastChange lastChange, long version
  ) {
    return new Customer(id, tenantId, code, details, status, createdAt,
        createdBy, lastChange, version);
  }

  /** Replaces the details. Every rule is checked before anything changes. */
  public void changeDetails(
      long expectedVersion, CustomerDetails changed, ActorId actor,
      UUID eventId, Instant at
  ) {
    Objects.requireNonNull(changed);
    check(new CustomerVersionMustBeCurrentRule(version, expectedVersion));
    check(new CustomerDetailsMustChangeRule(details.equals(changed)));
    LastChange change = new LastChange(at, actor);
    details = changed;
    lastChange = change;
    registerEvent(new CustomerDetailsUpdated(
        eventId, id, tenantId, code, details.type(), at));
  }

  public void deactivate(ActorId actor, UUID eventId, Instant at) {
    check(new CustomerMustNotBeAlreadyInactiveRule(status));
    LastChange change = new LastChange(at, actor);
    status = CustomerStatus.INACTIVE;
    lastChange = change;
    registerEvent(new CustomerDeactivated(
        eventId, id, tenantId, code, details.type(), at));
  }

  public void reactivate(ActorId actor, UUID eventId, Instant at) {
    check(new CustomerMustNotBeAlreadyActiveRule(status));
    LastChange change = new LastChange(at, actor);
    status = CustomerStatus.ACTIVE;
    lastChange = change;
    registerEvent(new CustomerReactivated(
        eventId, id, tenantId, code, details.type(), at));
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

  public LastChange lastChange() {
    return lastChange;
  }

  public long version() {
    return version;
  }

  private static void check(BusinessRule rule) {
    if (rule.isBroken()) {
      throw new BusinessRuleViolationException(rule);
    }
  }
}
