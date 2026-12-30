package com.zim.organization.application.query;

import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.util.Objects;
import java.util.Set;

public record TenantStoresQuery(TenantId tenantId, Set<StoreId> storeIds) {

  public TenantStoresQuery {
    Objects.requireNonNull(tenantId, "Tenant id cannot be null");
    storeIds = Set.copyOf(storeIds);
  }
}
