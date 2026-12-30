package com.zim.identity.application.command;

import com.zim.shared.domain.TenantId;

import java.util.UUID;

public record DeactivateUserCommand(TenantId tenantId, UUID userId) {
}
