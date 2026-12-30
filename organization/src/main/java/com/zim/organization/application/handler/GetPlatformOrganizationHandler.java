package com.zim.organization.application.handler;

import com.zim.organization.application.exception.OrganizationNotFoundException;
import com.zim.organization.application.port.OwnerContactLookup;
import com.zim.organization.application.port.PlatformOrganizationReader;
import com.zim.organization.application.result.OwnOrganizationResult;
import com.zim.organization.application.result.PlatformOrganizationDetail;
import com.zim.organization.domain.model.Organization;
import com.zim.organization.domain.repository.OrganizationRepository;
import com.zim.organization.domain.valueobject.OrganizationId;
import com.zim.shared.domain.TenantId;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class GetPlatformOrganizationHandler {

  private final PlatformOrganizationReader reader;
  private final OrganizationRepository repository;
  private final OwnerContactLookup owners;

  public GetPlatformOrganizationHandler(
      PlatformOrganizationReader reader,
      OrganizationRepository repository,
      OwnerContactLookup owners
  ) {
    this.reader = Objects.requireNonNull(reader);
    this.repository = Objects.requireNonNull(repository);
    this.owners = Objects.requireNonNull(owners);
  }

  public PlatformOrganizationDetail handle(UUID organizationId) {
    TenantId tenantId = reader.tenantOf(organizationId).orElseThrow(
        () -> new OrganizationNotFoundException(organizationId));
    Organization organization = repository
        .findById(tenantId, new OrganizationId(organizationId))
        .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
    OwnOrganizationResult view = OwnOrganizationResult.from(organization);
    return new PlatformOrganizationDetail(
        view.organizationId(),
        view.organizationName(),
        view.legalName(),
        view.currencyCode(),
        view.status(),
        view.headquartersId(),
        view.stores(),
        organization.createdAt(),
        owners.findOwnerEmails(Set.of(tenantId)).get(tenantId)
    );
  }
}
