package com.zim.organization.application.result;

import java.util.Map;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PlatformOrganizationPage(
    List<Item> items,
    int page,
    int size,
    long totalElements,
    Map<String, Long> countsByStatus
) {

  public record Item(
      UUID organizationId,
      UUID tenantId,
      String organizationName,
      String legalName,
      String currencyCode,
      String status,
      Instant createdAt,
      String ownerEmail
  ) {

    public Item withOwnerEmail(String email) {
      return new Item(organizationId, tenantId, organizationName, legalName,
          currencyCode, status, createdAt, email);
    }
  }
}
