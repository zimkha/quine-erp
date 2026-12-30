package com.zim.organization.presentation.rest.response;

import java.time.Instant;
import java.util.UUID;

public record PlatformStoreReactivationResponse(
    UUID organizationId,
    UUID storeId,
    boolean active,
    Instant reactivatedAt
) {
}
