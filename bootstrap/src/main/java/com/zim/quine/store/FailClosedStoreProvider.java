package com.zim.quine.store;

import com.zim.shared.domain.StoreId;
import com.zim.shared.store.CurrentStoreProvider;
import com.zim.shared.tenant.TenantNotResolvedException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Default provider until authentication exists: nobody is identified, so no
 * store can be granted. Removed with T11c-2.
 */
@Component
@Profile("!smoke")
public class FailClosedStoreProvider implements CurrentStoreProvider {

  @Override
  public StoreId currentStore() {
    throw new TenantNotResolvedException();
  }
}
