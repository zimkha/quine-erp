package com.zim.organization.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "platform_audit_log", schema = "organization")
public class PlatformAuditLogEntity {

  @Id
  @Column(name = "id")
  private UUID id;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  @Column(name = "actor_id", nullable = false)
  private UUID actorId;

  @Column(name = "action", nullable = false, length = 20)
  private String action;

  @Column(name = "organization_id", nullable = false)
  private UUID organizationId;

  @Column(name = "store_id")
  private UUID storeId;

  @Column(name = "tenant_id", nullable = false)
  private UUID tenantId;

  @Column(name = "reason", length = 500)
  private String reason;

  protected PlatformAuditLogEntity() {
    // Required by JPA
  }

  public PlatformAuditLogEntity(
      UUID id,
      Instant occurredAt,
      UUID actorId,
      String action,
      UUID organizationId,
      UUID storeId,
      UUID tenantId,
      String reason
  ) {
    this.id = id;
    this.occurredAt = occurredAt;
    this.actorId = actorId;
    this.action = action;
    this.organizationId = organizationId;
    this.storeId = storeId;
    this.tenantId = tenantId;
    this.reason = reason;
  }
}
