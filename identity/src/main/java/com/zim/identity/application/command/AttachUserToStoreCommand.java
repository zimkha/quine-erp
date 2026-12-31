package com.zim.identity.application.command;

import com.zim.shared.domain.TenantId;

import java.util.Objects;
import java.util.UUID;

/** {@code storeId} is the store being granted, not the caller's current one. */
public record AttachUserToStoreCommand(
    TenantId tenantId,
    UUID userId,
    UUID storeId
) {

  public AttachUserToStoreCommand {
    Objects.requireNonNull(tenantId, "Tenant id cannot be null");
    Objects.requireNonNull(userId, "User id cannot be null");
    Objects.requireNonNull(storeId, "Store id cannot be null");
  }
}
