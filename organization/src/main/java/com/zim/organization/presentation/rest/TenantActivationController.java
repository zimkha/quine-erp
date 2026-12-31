package com.zim.organization.presentation.rest;

import com.zim.organization.application.command.ActivateOrganizationCommand;
import com.zim.organization.application.handler.ActivateOrganizationHandler;
import com.zim.organization.application.result.ActivateOrganizationResult;
import com.zim.organization.presentation.rest.response.ActivateOrganizationResponse;
import com.zim.shared.domain.TenantId;
import com.zim.shared.tenant.CurrentTenantProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;
import java.util.UUID;

/**
 * Self-activation by the tenant. <strong>Not loaded by the application</strong>:
 * a platform administrator activates organizations
 * ({@link PlatformOrganizationController}). To be removed with its tests (T9d).
 */
@RestController
@RequestMapping("/api/organizations/{id}")
public class TenantActivationController {

  private final CurrentTenantProvider currentTenantProvider;
  private final ActivateOrganizationHandler activateOrganizationHandler;

  public TenantActivationController(
      CurrentTenantProvider currentTenantProvider,
      ActivateOrganizationHandler activateOrganizationHandler
  ) {
    this.currentTenantProvider = Objects.requireNonNull(currentTenantProvider);
    this.activateOrganizationHandler =
        Objects.requireNonNull(activateOrganizationHandler);
  }

  /**
   * Activates the tenant's newly registered organization. There is no
   * request body; any body sent is ignored. Only a
   * {@code PENDING_ACTIVATION} organization can be activated: a repeat is
   * answered with 409 {@code ORGANIZATION_ALREADY_ACTIVE}, which clients
   * treat as "target state already reached", and a {@code SUSPENDED} or
   * {@code CLOSED} one with 409 {@code ORGANIZATION_CANNOT_BE_ACTIVATED}.
   * The response does not echo the tenant.
   */
  @PostMapping("/activation")
  public ResponseEntity<ActivateOrganizationResponse> activateOrganization(
      @PathVariable("id") UUID id
  ) {
    TenantId tenantId = currentTenantProvider.currentTenant();

    ActivateOrganizationResult result = activateOrganizationHandler.handle(
        new ActivateOrganizationCommand(tenantId, id)
    );

    ActivateOrganizationResponse response = new ActivateOrganizationResponse(
        result.organizationId(),
        result.status(),
        result.activatedAt()
    );

    return ResponseEntity.ok(response);
  }
}
