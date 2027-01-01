package com.zim.customer.application.command;

import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.TenantId;

import java.util.Objects;
import java.util.UUID;

public record ReactivateCustomerCommand(
    TenantId tenantId, ActorId actorId, UUID customerId
) {

  public ReactivateCustomerCommand {
    Objects.requireNonNull(tenantId);
    Objects.requireNonNull(actorId);
    Objects.requireNonNull(customerId);
  }
}
