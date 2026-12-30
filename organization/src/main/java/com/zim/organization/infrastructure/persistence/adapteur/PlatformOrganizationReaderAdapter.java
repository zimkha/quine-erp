package com.zim.organization.infrastructure.persistence.adapteur;

import com.zim.organization.domain.model.OrganizationStatus;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
  public PlatformOrganizationPage find(
      String status, String query, int page, int size
  ) {
    var result = repository.search(
        status == null ? allStatuses() : List.of(status),
        pattern(query),
        PageRequest.of(page, size, Sort.by("createdAt", "id")));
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
        result.getTotalElements(),
        countsByStatus(query)
    );
  }

  @Override
  public Map<String, Long> countsByStatus(String query) {
    Map<String, Long> counts = new LinkedHashMap<>();
    allStatuses().forEach(status -> counts.put(status, 0L));
    repository.countByStatus(pattern(query))
        .forEach(row -> counts.put(row.getStatus(), row.getTotal()));
    return counts;
  }

  private static List<String> allStatuses() {
    return Arrays.stream(OrganizationStatus.values()).map(Enum::name).toList();
  }

  /** The caller's {@code %} and {@code _} are ordinary characters. */
  private static String pattern(String query) {
    if (query == null) {
      return "%";
    }
    return "%" + query.toLowerCase(Locale.ROOT)
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_") + "%";
  }

  @Override
  public Optional<TenantId> tenantOf(UUID organizationId) {
    return repository.findById(organizationId)
        .map(entity -> new TenantId(entity.getTenantId()));
  }
}
