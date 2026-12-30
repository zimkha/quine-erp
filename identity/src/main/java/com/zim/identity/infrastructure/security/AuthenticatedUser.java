package com.zim.identity.infrastructure.security;

import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.util.Set;

/** The caller of a tenant request, built from the database. */
public record AuthenticatedUser(
    UserId userId,
    TenantId tenantId,
    Role role,
    Set<StoreId> storeIds
) {
}
