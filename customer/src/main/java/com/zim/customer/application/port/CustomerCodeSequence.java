package com.zim.customer.application.port;

import com.zim.shared.domain.TenantId;

/**
 * The next number of a tenant's generated codes, reserved by the current
 * transaction: concurrent creations of a tenant get different numbers.
 */
@FunctionalInterface
public interface CustomerCodeSequence {

  long next(TenantId tenantId);
}
