package com.zim.catalog.application.query;

import com.zim.catalog.domain.model.ProductStatus;
import com.zim.shared.domain.TenantId;

/** {@code text} and {@code status} are filters, null when not asked for. */
public record ListProductsQuery(
    TenantId tenantId,
    String text,
    ProductStatus status,
    int page,
    int size
) {}
