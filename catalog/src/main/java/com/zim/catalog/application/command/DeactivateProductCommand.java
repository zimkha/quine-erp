package com.zim.catalog.application.command;

import com.zim.shared.domain.TenantId;

import java.util.UUID;

public record DeactivateProductCommand(TenantId tenantId, UUID productId) {}
