package com.zim.supplier.application.port;

import com.zim.shared.domain.TenantId;

/**
 * The next number of a tenant's generated codes, reserved by the current
 * transaction: concurrent creations of a tenant get different numbers.
 */
@FunctionalInterface
public interface SupplierCodeSequence {

  long next(TenantId tenantId);
}
