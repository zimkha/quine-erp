package com.zim.organization.application.port;

import com.zim.organization.application.result.TenantStoreResult;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.util.List;
import java.util.Set;

/** Read side. Returns only the stores owned by {@code tenantId}. */
@FunctionalInterface
public interface TenantStoreReader {

  List<TenantStoreResult> findByIds(TenantId tenantId, Set<StoreId> storeIds);
}
