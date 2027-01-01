package com.zim.customer.application.command;

import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.TenantId;

import java.util.Objects;
import java.util.UUID;

/** Values as received: the handler turns them into value objects. */
public record UpdateCustomerCommand(
    TenantId tenantId,
    ActorId actorId,
    UUID customerId,
    String type,
    String name,
    String phone,
    String email,
    String address,
    String city,
    String taxIdentifier,
    String note,
    long expectedVersion
) {

  public UpdateCustomerCommand {
    Objects.requireNonNull(tenantId);
    Objects.requireNonNull(actorId);
    Objects.requireNonNull(customerId);
    // Never the creation's default: a company must not become an individual.
    Objects.requireNonNull(type);
  }

  /** Personal data must not reach a log through this record. */
  @Override
  public String toString() {
    return "UpdateCustomerCommand[tenantId=" + tenantId
        + ", customerId=" + customerId + "]";
  }
}
