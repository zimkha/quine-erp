package com.zim.supplier.application.query;

import com.zim.shared.domain.TenantId;

import java.util.UUID;

public record GetSupplierQuery(TenantId tenantId, UUID supplierId) {}
