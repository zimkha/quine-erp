package com.zim.organization.application.handler;

import com.zim.organization.application.port.PlatformAuditEntry;
import com.zim.organization.application.result.PlatformActionResult;
import com.zim.organization.domain.model.Organization;

import java.util.Objects;
import java.util.UUID;

public class PlatformReinstateOrganizationHandler {

  private final PlatformOrganizationAction action;

  public PlatformReinstateOrganizationHandler(PlatformOrganizationAction action) {
    this.action = Objects.requireNonNull(action);
  }

  public PlatformActionResult handle(UUID organizationId, UUID actorId) {
    return action.run(organizationId, actorId,
        PlatformAuditEntry.Action.REINSTATED, null,
        Organization::reinstate);
  }
}
