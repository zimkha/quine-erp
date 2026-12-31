package com.zim.organization.application.result;

import com.zim.shared.domain.StoreId;

public record TenantStoreResult(
    StoreId id,
    String code,
    String name,
    boolean active
) {
}
