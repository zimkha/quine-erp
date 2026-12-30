package com.zim.identity.presentation.rest.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateUserResponse(
    UUID userId,
    String email,
    String role,
    List<UUID> storeIds,
    Instant createdAt
) {
}
