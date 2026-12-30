package com.zim.identity.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "store_memberships", schema = "identity")
public class StoreMembershipEntity {

  @Id
  @Column(name = "id", nullable = false, updatable = false)
  private UUID id;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Column(name = "tenant_id", nullable = false, updatable = false)
  private UUID tenantId;

  @Column(name = "store_id", nullable = false, updatable = false)
  private UUID storeId;

  @Column(name = "attached_at", nullable = false, updatable = false)
  private Instant attachedAt;

  protected StoreMembershipEntity() {
  }

  public StoreMembershipEntity(
      UUID id,
      UUID userId,
      UUID tenantId,
      UUID storeId,
      Instant attachedAt
  ) {
    this.id = id;
    this.userId = userId;
    this.tenantId = tenantId;
    this.storeId = storeId;
    this.attachedAt = attachedAt;
  }

  public UUID getId() {
    return id;
  }

  public UUID getUserId() {
    return userId;
  }

  public UUID getTenantId() {
    return tenantId;
  }

  public UUID getStoreId() {
    return storeId;
  }

  public Instant getAttachedAt() {
    return attachedAt;
  }
}
