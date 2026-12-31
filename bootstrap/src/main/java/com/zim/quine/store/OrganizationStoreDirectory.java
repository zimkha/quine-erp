package com.zim.quine.store;

import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.application.port.StoreSnapshot;
import com.zim.organization.application.handler.FindTenantStoresHandler;
import com.zim.organization.application.query.TenantStoresQuery;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Gives identity its view of the stores owned by organization. Lives in
 * bootstrap, the only module that knows both.
 */
@Component
class OrganizationStoreDirectory implements StoreDirectory {

  private final FindTenantStoresHandler findTenantStoresHandler;

  OrganizationStoreDirectory(FindTenantStoresHandler findTenantStoresHandler) {
    this.findTenantStoresHandler = Objects.requireNonNull(
        findTenantStoresHandler,
        "Find tenant stores handler cannot be null"
    );
  }

  @Override
  public Optional<StoreSnapshot> find(TenantId tenantId, StoreId storeId) {
    return findAll(tenantId, Set.of(storeId)).stream().findFirst();
  }

  @Override
  public List<StoreSnapshot> findAll(
      TenantId tenantId,
      Collection<StoreId> storeIds
  ) {
    return findTenantStoresHandler
        .handle(new TenantStoresQuery(tenantId, Set.copyOf(storeIds)))
        .stream()
        .map(store -> new StoreSnapshot(
            store.id(),
            store.code(),
            store.name(),
            store.active()
        ))
        .toList();
  }
}
