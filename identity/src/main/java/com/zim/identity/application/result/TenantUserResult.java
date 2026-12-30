package com.zim.identity.application.result;

import java.util.List;
import java.util.UUID;

public record TenantUserResult(
    UUID userId,
    String email,
    String role,
    boolean active,
    List<UUID> storeIds
) {
}
