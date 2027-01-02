package com.zim.supplier.application.command;

import java.math.BigDecimal;
import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.TenantId;

import java.util.Objects;

/** Values as received: the handler turns them into value objects. */
public record CreateSupplierCommand(
    TenantId tenantId,
    ActorId actorId,
    String code,
    String name,
    String phone,
    String email,
    String address,
    String city,
    String country,
    String taxIdentifier,
    BigDecimal paymentTermDays,
    String note
) {

  public CreateSupplierCommand {
    Objects.requireNonNull(tenantId);
    Objects.requireNonNull(actorId);
  }

  /** Personal data must not reach a log through this record. */
  @Override
  public String toString() {
    return "CreateSupplierCommand[tenantId=" + tenantId + "]";
  }
}
