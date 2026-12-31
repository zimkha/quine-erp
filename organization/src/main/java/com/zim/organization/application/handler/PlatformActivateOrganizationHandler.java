package com.zim.organization.application.handler;

import com.zim.organization.application.port.PlatformAuditEntry;
import com.zim.organization.application.port.PlatformAuditTrail;
import com.zim.shared.domain.TenantId;
import com.zim.organization.application.command.ActivateOrganizationCommand;
import com.zim.organization.application.exception.OrganizationNotFoundException;
import com.zim.organization.application.port.PlatformOrganizationReader;
import com.zim.organization.application.result.ActivateOrganizationResult;

import java.util.Objects;
import java.util.UUID;

/**
 * Activation decided by the platform: finds the organization's tenant, then
 * runs the same use case (and rules) as any activation.
 */
public class PlatformActivateOrganizationHandler {

  private final PlatformOrganizationReader reader;
  private final ActivateOrganizationHandler activate;

  private final PlatformAuditTrail auditTrail;

  public PlatformActivateOrganizationHandler(
      PlatformOrganizationReader reader,
      ActivateOrganizationHandler activate,
      PlatformAuditTrail auditTrail
  ) {
    this.auditTrail = Objects.requireNonNull(auditTrail);
    this.reader = Objects.requireNonNull(reader);
    this.activate = Objects.requireNonNull(activate);
  }

  public ActivateOrganizationResult handle(UUID organizationId, UUID actorId) {
    Objects.requireNonNull(actorId, "Actor id cannot be null");
    TenantId tenantId = reader.tenantOf(organizationId).orElseThrow(
        () -> new OrganizationNotFoundException(organizationId));
    ActivateOrganizationResult result = activate.handle(
        new ActivateOrganizationCommand(tenantId, organizationId));
    auditTrail.append(new PlatformAuditEntry(
        result.activatedAt(), actorId, PlatformAuditEntry.Action.ACTIVATED,
        organizationId, null, tenantId, null));
    return result;
  }
}
