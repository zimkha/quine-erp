package com.zim.organization.presentation.rest.response;

import java.util.Map;
import com.zim.organization.application.result.PlatformOrganizationPage;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** No tenant id: the platform does not need it. */
public record PlatformOrganizationListResponse(
    List<Item> items,
    int page,
    int size,
    long totalElements,
    Map<String, Long> countsByStatus
) {

  public record Item(
      UUID organizationId,
      String organizationName,
      String legalName,
      String currencyCode,
      String status,
      Instant createdAt,
      String ownerEmail
  ) {
  }

  public static PlatformOrganizationListResponse from(
      PlatformOrganizationPage result
  ) {
    return new PlatformOrganizationListResponse(
        result.items().stream()
            .map(item -> new Item(
                item.organizationId(),
                item.organizationName(),
                item.legalName(),
                item.currencyCode(),
                item.status(),
                item.createdAt(),
                item.ownerEmail()))
            .toList(),
        result.page(),
        result.size(),
        result.totalElements(),
        result.countsByStatus()
    );
  }
}
