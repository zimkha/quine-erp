package com.zim.identity.presentation.rest.response;

import java.time.Instant;
import java.util.UUID;

public record AttachStoreResponse(UUID userId, UUID storeId, Instant attachedAt) {
}
