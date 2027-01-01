package com.zim.catalog.application.query;

import com.zim.catalog.domain.model.ProductStatus;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.shared.domain.TenantId;

/** {@code text}, {@code status} and {@code unit} are filters, null when not asked for. */
public record ListProductsQuery(
    TenantId tenantId,
    String text,
    ProductStatus status,
    UnitOfMeasure unit,
    int page,
    int size
) {}
