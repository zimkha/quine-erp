package com.zim.quine.smoke;

import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.application.port.StoreSnapshot;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.shared.store.CurrentStoreProvider;
import com.zim.shared.store.RequestedStore;
import com.zim.shared.store.StoreNotFoundException;
import com.zim.shared.tenant.CurrentTenantProvider;
import com.zim.shared.tenant.TenantNotResolvedException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Objects;

/**
 * Local smoke runs only. Only the tenant is forged ({@link SmokeTenantProvider},
 * whose profile guard covers this bean too): the X-Store-Id header is checked
 * against that tenant's active stores, so it is never an authority. There is no
 * user, hence no membership check. Removed with T11c-2.
 */
@Component
@Profile("smoke")
class SmokeStoreProvider implements CurrentStoreProvider {

  private final CurrentTenantProvider tenantProvider;
  private final StoreDirectory storeDirectory;

  SmokeStoreProvider(
      CurrentTenantProvider tenantProvider,
      StoreDirectory storeDirectory
  ) {
    this.tenantProvider = Objects.requireNonNull(tenantProvider);
    this.storeDirectory = Objects.requireNonNull(storeDirectory);
  }

  @Override
  public StoreId currentStore() {
    TenantId tenant = tenantProvider.currentTenant();
    if (!(RequestContextHolder.getRequestAttributes()
        instanceof ServletRequestAttributes servlet)) {
      throw new TenantNotResolvedException();
    }
    StoreId requested = RequestedStore.parse(
        servlet.getRequest().getHeader(RequestedStore.HEADER));

    if (storeDirectory.find(tenant, requested)
        .filter(StoreSnapshot::active)
        .isEmpty()) {
      throw new StoreNotFoundException();
    }
    return requested;
  }
}
