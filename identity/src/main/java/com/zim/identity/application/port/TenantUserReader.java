package com.zim.identity.application.port;

import com.zim.identity.application.result.TenantUserResult;
import com.zim.shared.domain.TenantId;

import java.util.List;

@FunctionalInterface
public interface TenantUserReader {

  /** Every user of the tenant, oldest first, with the stores they are on. */
  List<TenantUserResult> findByTenant(TenantId tenantId);
}
