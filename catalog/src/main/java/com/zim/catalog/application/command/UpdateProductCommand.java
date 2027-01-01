package com.zim.catalog.application.command;

import com.zim.shared.domain.TenantId;

import java.util.UUID;

public record UpdateProductCommand(
    TenantId tenantId,
    UUID productId,
    String name,
    String description,
    String unit,
    long expectedVersion
) {}
