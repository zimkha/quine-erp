package com.zim.identity.application.result;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateUserResult(
    UUID userId,
    String email,
    String role,
    List<UUID> storeIds,
    Instant createdAt
) {
}
