package com.zim.organization.application.handler;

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

  public PlatformActivateOrganizationHandler(
      PlatformOrganizationReader reader,
      ActivateOrganizationHandler activate
  ) {
    this.reader = Objects.requireNonNull(reader);
    this.activate = Objects.requireNonNull(activate);
  }

  public ActivateOrganizationResult handle(UUID organizationId) {
    return activate.handle(new ActivateOrganizationCommand(
        reader.tenantOf(organizationId).orElseThrow(
            () -> new OrganizationNotFoundException(organizationId)),
        organizationId
    ));
  }
}
