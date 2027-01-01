package com.zim.identity.application.query;

import com.zim.identity.domain.valueobject.Role;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.util.Objects;

/**
 * Every filter is null when not asked for. {@code paging} is null for the whole
 * list: a temporary exception to pagination (LIST-1, removed by LIST-2).
 */
public record ListUsersQuery(
    TenantId tenantId,
    String text,
    Role role,
    Boolean active,
    StoreId storeId,
    Paging paging
) {

  public ListUsersQuery {
    Objects.requireNonNull(tenantId, "Tenant id cannot be null");
  }

  public record Paging(int page, int size) {}
}
