package com.zim.identity.infrastructure.security;

import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.application.port.StoreSnapshot;
import com.zim.shared.domain.StoreId;
import com.zim.shared.store.CurrentStoreProvider;
import com.zim.shared.store.RequestedStore;
import com.zim.shared.store.StoreNotFoundException;
import com.zim.shared.tenant.TenantNotResolvedException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Objects;

/**
 * X-Store-Id is a request, granted only if the user is attached to that store
 * and it is active. No default, even with a single store.
 */
public final class IdentityCurrentStoreProvider
    implements CurrentStoreProvider {

  private final StoreDirectory storeDirectory;

  public IdentityCurrentStoreProvider(StoreDirectory storeDirectory) {
    this.storeDirectory = Objects.requireNonNull(storeDirectory);
  }

  @Override
  public StoreId currentStore() {
    AuthenticatedUser user = SecurityContextPrincipal.require();
    if (!(RequestContextHolder.getRequestAttributes()
        instanceof ServletRequestAttributes servlet)) {
      throw new TenantNotResolvedException();
    }
    StoreId requested = RequestedStore.parse(
        servlet.getRequest().getHeader(RequestedStore.HEADER));

    if (!user.storeIds().contains(requested)
        || storeDirectory.find(user.tenantId(), requested)
            .filter(StoreSnapshot::active)
            .isEmpty()) {
      throw new StoreNotFoundException();
    }
    return requested;
  }
}
