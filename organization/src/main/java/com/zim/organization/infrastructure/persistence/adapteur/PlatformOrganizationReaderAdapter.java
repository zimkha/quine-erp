package com.zim.organization.infrastructure.persistence.adapteur;

import com.zim.organization.application.port.PlatformOrganizationReader;
import com.zim.organization.application.result.PlatformOrganizationPage;
import com.zim.organization.infrastructure.persistence.repository.SpringDataOrganizationRepository;
import com.zim.shared.domain.TenantId;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class PlatformOrganizationReaderAdapter
    implements PlatformOrganizationReader {

  private final SpringDataOrganizationRepository repository;

  public PlatformOrganizationReaderAdapter(
      SpringDataOrganizationRepository repository
  ) {
    this.repository = Objects.requireNonNull(repository);
  }

  @Override
  public PlatformOrganizationPage find(String status, int page, int size) {
    PageRequest request =
        PageRequest.of(page, size, Sort.by("createdAt", "id"));
    var result = status == null
        ? repository.findAll(request)
        : repository.findByStatus(status, request);
    return new PlatformOrganizationPage(
        result.getContent().stream()
            .map(entity -> new PlatformOrganizationPage.Item(
                entity.getId(),
                entity.getTenantId(),
                entity.getName(),
                entity.getLegalName(),
                entity.getCurrency(),
                entity.getStatus(),
                entity.getCreatedAt(),
                null
            ))
            .toList(),
        page,
        size,
        result.getTotalElements()
    );
  }

  @Override
  public Optional<TenantId> tenantOf(UUID organizationId) {
    return repository.findById(organizationId)
        .map(entity -> new TenantId(entity.getTenantId()));
  }
}
