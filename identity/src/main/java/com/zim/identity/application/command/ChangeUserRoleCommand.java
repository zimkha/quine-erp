package com.zim.identity.application.command;

import com.zim.shared.domain.TenantId;

import java.util.UUID;

public record ChangeUserRoleCommand(TenantId tenantId, UUID userId, String role) {
}
