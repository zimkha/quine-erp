package com.zim.organization.application.handler;

import com.zim.organization.application.query.TenantStoresQuery;
import com.zim.organization.application.result.TenantStoreResult;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class FindTenantStoresHandlerTest {

  @Test
  void shouldAskTheReaderForTheTenantsStores() {
    TenantId tenant = TenantId.generate();
    StoreId store = StoreId.generate();
    TenantStoreResult found = new TenantStoreResult(store, "C", "N", true);
    FindTenantStoresHandler handler = new FindTenantStoresHandler(
        (tenantId, ids) -> {
          assertThat(tenantId).isEqualTo(tenant);
          assertThat(ids).containsExactly(store);
          return List.of(found);
        }
    );

    assertThat(handler.handle(new TenantStoresQuery(tenant, Set.of(store))))
        .containsExactly(found);
  }

  @Test
  void shouldNotReadAnythingForAnEmptyRequest() {
    FindTenantStoresHandler handler = new FindTenantStoresHandler(
        (tenantId, ids) -> {
          throw new AssertionError("no read expected");
        }
    );

    assertThat(handler.handle(
        new TenantStoresQuery(TenantId.generate(), Set.of())
    )).isEmpty();
  }
}
