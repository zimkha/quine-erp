package com.zim.customer.application.command;

import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.TenantId;

import java.util.Objects;

/** Values as received: the handler turns them into value objects. */
public record CreateCustomerCommand(
    TenantId tenantId,
    ActorId actorId,
    String code,
    String type,
    String name,
    String phone,
    String email,
    String address,
    String city,
    String taxIdentifier,
    String note
) {

  public CreateCustomerCommand {
    Objects.requireNonNull(tenantId);
    Objects.requireNonNull(actorId);
  }

  /** Personal data must not reach a log through this record. */
  @Override
  public String toString() {
    return "CreateCustomerCommand[tenantId=" + tenantId + "]";
  }
}
