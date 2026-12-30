package com.zim.organization.application.handler;

import com.zim.organization.application.port.PlatformAuditEntry;
import com.zim.organization.application.result.PlatformActionResult;
import com.zim.organization.domain.model.Organization;
import com.zim.organization.domain.valueobject.Reason;

import java.util.Objects;
import java.util.UUID;

public class PlatformSuspendOrganizationHandler {

  private final PlatformOrganizationAction action;

  public PlatformSuspendOrganizationHandler(PlatformOrganizationAction action) {
    this.action = Objects.requireNonNull(action);
  }

  public PlatformActionResult handle(UUID organizationId, UUID actorId, Reason reason) {
    Objects.requireNonNull(reason, "Reason cannot be null");
    return action.run(organizationId, actorId,
        PlatformAuditEntry.Action.SUSPENDED, reason,
        Organization::suspend);
  }
}
