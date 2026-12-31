package com.zim.catalog.application.query;

import com.zim.shared.domain.TenantId;

import java.util.UUID;

public record GetProductQuery(TenantId tenantId, UUID productId) {}
