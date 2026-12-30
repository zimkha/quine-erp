package com.zim.organization.infrastructure.persistence.adapteur;

import com.zim.organization.application.port.TenantStatusReader;
import com.zim.organization.domain.model.OrganizationStatus;
import com.zim.organization.infrastructure.persistence.repository.SpringDataOrganizationRepository;
import com.zim.shared.domain.TenantId;

import java.util.Objects;
import java.util.Optional;

public final class TenantStatusReaderAdapter implements TenantStatusReader {

  private final SpringDataOrganizationRepository repository;

  public TenantStatusReaderAdapter(SpringDataOrganizationRepository repository) {
    this.repository = Objects.requireNonNull(repository);
  }

  @Override
  public Optional<OrganizationStatus> statusOf(TenantId tenantId) {
    return repository.findFirstByTenantId(tenantId.value())
        .map(entity -> OrganizationStatus.valueOf(entity.getStatus()));
  }
}
