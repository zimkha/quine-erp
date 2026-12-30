package com.zim.organization.application.port;

import com.zim.organization.domain.valueobject.Reason;
import com.zim.shared.domain.TenantId;

import java.time.Instant;
import java.util.UUID;

/** One platform action; {@code reason} is null for activation and reinstatement. */
public record PlatformAuditEntry(
    Instant occurredAt,
    UUID actorId,
    Action action,
    UUID organizationId,
    UUID storeId,
    TenantId tenantId,
    Reason reason
) {

  public enum Action {
    ACTIVATED, SUSPENDED, REINSTATED, REJECTED,
    STORE_DEACTIVATED, STORE_REACTIVATED
  }
}
