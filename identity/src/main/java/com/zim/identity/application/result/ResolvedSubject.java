package com.zim.identity.application.result;

import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.util.Set;

/** Who a token subject is, as known by the platform. */
public record ResolvedSubject(
    UserId userId,
    TenantId tenantId,
    Role role,
    Set<StoreId> storeIds
) {

  public ResolvedSubject {
    storeIds = Set.copyOf(storeIds);
  }
}
