package com.zim.identity.application.result;

import java.time.Instant;
import java.util.UUID;

public record AttachUserToStoreResult(
    UUID userId,
    UUID storeId,
    Instant attachedAt
) {
}
