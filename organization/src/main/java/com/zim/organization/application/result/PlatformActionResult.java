package com.zim.organization.application.result;

import java.time.Instant;
import java.util.UUID;

public record PlatformActionResult(
    UUID organizationId,
    String status,
    Instant occurredAt
) {
}
