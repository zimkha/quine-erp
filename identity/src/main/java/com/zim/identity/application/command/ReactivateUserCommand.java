package com.zim.identity.application.command;

import com.zim.shared.domain.TenantId;

import java.util.UUID;

public record ReactivateUserCommand(TenantId tenantId, UUID userId) {
}
