package com.zim.catalog.application.command;

import com.zim.shared.domain.TenantId;

public record CreateProductCommand(
    TenantId tenantId,
    String sku,
    String name,
    String description,
    String unit
) {}
