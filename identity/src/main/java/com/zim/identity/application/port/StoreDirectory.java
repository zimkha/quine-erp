package com.zim.identity.application.port;

import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * What identity needs to know about stores, which another module owns. A
 * store of another tenant is reported as absent. Inactive stores are
 * returned, flagged: the caller decides.
 */
public interface StoreDirectory {

  Optional<StoreSnapshot> find(TenantId tenantId, StoreId storeId);

  List<StoreSnapshot> findAll(TenantId tenantId, Collection<StoreId> storeIds);
}
