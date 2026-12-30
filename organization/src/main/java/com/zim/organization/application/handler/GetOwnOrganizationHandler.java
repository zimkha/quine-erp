package com.zim.organization.application.handler;

import com.zim.organization.application.result.OwnOrganizationResult;
import com.zim.organization.domain.model.Organization;
import com.zim.organization.domain.repository.OrganizationRepository;
import com.zim.shared.domain.TenantId;

import java.util.Objects;

/** Answers whatever the status, so the client can learn it. */
public class GetOwnOrganizationHandler {

  private final OrganizationRepository repository;

  public GetOwnOrganizationHandler(OrganizationRepository repository) {
    this.repository = Objects.requireNonNull(repository);
  }

  public OwnOrganizationResult handle(TenantId tenantId) {
    Organization organization = repository.findByTenantId(tenantId)
        .orElseThrow(() -> new IllegalStateException(
            "Tenant without organization"));
    return OwnOrganizationResult.from(organization);
  }
}
