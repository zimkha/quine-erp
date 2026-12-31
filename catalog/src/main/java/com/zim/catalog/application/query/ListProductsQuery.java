package com.zim.catalog.application.query;

import com.zim.shared.domain.TenantId;

public record ListProductsQuery(TenantId tenantId, int page, int size) {}
