package com.zim.organization.infrastructure.persistence.adapteur;

import com.zim.organization.application.port.PlatformAuditEntry;
import com.zim.organization.application.port.PlatformAuditTrail;
import com.zim.organization.infrastructure.persistence.entity.PlatformAuditLogEntity;
import jakarta.persistence.EntityManager;

import java.util.Objects;
import java.util.UUID;

/** Insert only: no other operation exists. */
public final class PlatformAuditTrailAdapter implements PlatformAuditTrail {

  private final EntityManager entityManager;

  public PlatformAuditTrailAdapter(EntityManager entityManager) {
    this.entityManager = Objects.requireNonNull(entityManager);
  }

  @Override
  public void append(PlatformAuditEntry entry) {
    entityManager.persist(new PlatformAuditLogEntity(
        UUID.randomUUID(),
        entry.occurredAt(),
        entry.actorId(),
        entry.action().name(),
        entry.organizationId(),
        entry.storeId(),
        entry.tenantId().value(),
        entry.reason() == null ? null : entry.reason().value()));
    // A constraint violation surfaces before any event is published.
    entityManager.flush();
  }
}
