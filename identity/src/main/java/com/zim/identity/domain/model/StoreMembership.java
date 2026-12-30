package com.zim.identity.domain.model;

import com.zim.identity.domain.valueobject.StoreMembershipId;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.AggregateRoot;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.time.Instant;
import java.util.Objects;

/**
 * The right of a user to work on one store of their own tenant. It carries no
 * role: roles are decided in T8. Nothing in it can change after creation.
 */
public final class StoreMembership extends AggregateRoot {

  private final StoreMembershipId id;
  private final UserId userId;
  private final TenantId tenantId;
  private final StoreId storeId;
  private final Instant attachedAt;

  private StoreMembership(
      StoreMembershipId id,
      UserId userId,
      TenantId tenantId,
      StoreId storeId,
      Instant attachedAt
  ) {
    this.id = Objects.requireNonNull(id, "Store membership id cannot be null");
    this.userId = Objects.requireNonNull(userId, "User id cannot be null");
    this.tenantId = Objects.requireNonNull(tenantId, "Tenant id cannot be null");
    this.storeId = Objects.requireNonNull(storeId, "Store id cannot be null");
    this.attachedAt =
        Objects.requireNonNull(attachedAt, "Attached at cannot be null");
  }

  public static StoreMembership attach(
      StoreMembershipId id,
      UserId userId,
      TenantId tenantId,
      StoreId storeId,
      Instant attachedAt
  ) {
    return new StoreMembership(id, userId, tenantId, storeId, attachedAt);
  }

  /** Rebuilds a stored membership. No rule runs: it was valid when saved. */
  public static StoreMembership restore(
      StoreMembershipId id,
      UserId userId,
      TenantId tenantId,
      StoreId storeId,
      Instant attachedAt
  ) {
    return new StoreMembership(id, userId, tenantId, storeId, attachedAt);
  }

  public StoreMembershipId id() {
    return id;
  }

  public UserId userId() {
    return userId;
  }

  public TenantId tenantId() {
    return tenantId;
  }

  public StoreId storeId() {
    return storeId;
  }

  public Instant attachedAt() {
    return attachedAt;
  }
}
