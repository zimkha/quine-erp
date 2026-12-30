package com.zim.organization.presentation.rest;

import com.zim.organization.application.handler.GetOwnOrganizationHandler;
import com.zim.organization.application.result.OwnOrganizationResult;
import com.zim.shared.tenant.CurrentTenantProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
@RequestMapping("/api/organization")
public class OwnOrganizationController {

  private final CurrentTenantProvider currentTenantProvider;
  private final GetOwnOrganizationHandler handler;

  public OwnOrganizationController(
      CurrentTenantProvider currentTenantProvider,
      GetOwnOrganizationHandler handler
  ) {
    this.currentTenantProvider = Objects.requireNonNull(currentTenantProvider);
    this.handler = Objects.requireNonNull(handler);
  }

  /** The result carries no tenant id, so it is the response. */
  @GetMapping
  public OwnOrganizationResult get() {
    return handler.handle(currentTenantProvider.currentTenant());
  }
}
