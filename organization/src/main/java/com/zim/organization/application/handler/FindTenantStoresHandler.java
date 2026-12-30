package com.zim.organization.application.handler;

import com.zim.organization.application.port.TenantStoreReader;
import com.zim.organization.application.query.TenantStoresQuery;
import com.zim.organization.application.result.TenantStoreResult;

import java.util.List;
import java.util.Objects;

/**
 * Looks up stores of one tenant, for other modules (through bootstrap). An
 * unknown store and another tenant's store are simply missing from the result.
 */
public class FindTenantStoresHandler {

  private final TenantStoreReader storeReader;

  public FindTenantStoresHandler(TenantStoreReader storeReader) {
    this.storeReader =
        Objects.requireNonNull(storeReader, "Store reader cannot be null");
  }

  public List<TenantStoreResult> handle(TenantStoresQuery query) {
    Objects.requireNonNull(query, "Query cannot be null");

    if (query.storeIds().isEmpty()) {
      return List.of();
    }
    return storeReader.findByIds(query.tenantId(), query.storeIds());
  }
}
