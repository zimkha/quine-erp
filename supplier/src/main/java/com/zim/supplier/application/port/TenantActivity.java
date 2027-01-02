package com.zim.supplier.application.port;

import com.zim.shared.domain.TenantId;

/** Refuses a tenant whose organization is not active. Supplied by the application. */
@FunctionalInterface
public interface TenantActivity {

  void requireActive(TenantId tenantId);
}
