package com.zim.organization.infrastructure.persistence.adapteur;

import com.zim.organization.application.port.TenantStoreReader;
import com.zim.organization.application.result.TenantStoreResult;
import com.zim.organization.infrastructure.persistence.repository.SpringDataStoreRepository;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class TenantStoreReaderAdapter implements TenantStoreReader {

  private final SpringDataStoreRepository repository;

  public TenantStoreReaderAdapter(SpringDataStoreRepository repository) {
    this.repository = Objects.requireNonNull(repository);
  }

  @Override
  public List<TenantStoreResult> findByIds(
      TenantId tenantId,
      Set<StoreId> storeIds
  ) {
    return repository
        .findByTenantIdAndIdIn(
            tenantId.value(),
            storeIds.stream().map(StoreId::value).toList()
        )
        .stream()
        .map(store -> new TenantStoreResult(
            new StoreId(store.getId()),
            store.getCode(),
            store.getName(),
            store.isActive()
        ))
        .toList();
  }
}
