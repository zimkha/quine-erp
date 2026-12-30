package com.zim.organization.application.result;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** What the platform sees of one organization; also its response body. */
public record PlatformOrganizationDetail(
    UUID organizationId,
    String organizationName,
    String legalName,
    String currencyCode,
    String status,
    UUID headquartersId,
    List<OwnOrganizationResult.Store> stores,
    Instant createdAt,
    String ownerEmail
) {
}
