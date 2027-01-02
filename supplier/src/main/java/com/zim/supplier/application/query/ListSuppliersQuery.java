package com.zim.supplier.application.query;

import com.zim.supplier.domain.model.SupplierStatus;
import com.zim.shared.domain.TenantId;

/** Every filter is null when not asked for. */
public record ListSuppliersQuery(
    TenantId tenantId,
    String text,
    SupplierStatus status,
    String city,
    int page,
    int size
) {}
