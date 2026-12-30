package com.zim.organization.application.handler;

import com.zim.organization.application.exception.OrganizationNotFoundException;
import com.zim.organization.application.port.*;
import com.zim.organization.application.result.PlatformActionResult;
import com.zim.organization.domain.model.Organization;
import com.zim.organization.domain.repository.OrganizationRepository;
import com.zim.organization.domain.valueobject.OrganizationId;
import com.zim.organization.domain.valueobject.Reason;
import com.zim.shared.domain.TenantId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The steps shared by the platform's decisions: load across tenants, apply,
 * save (so a version conflict fails first), trace, then publish.
 */
public class PlatformOrganizationAction {

  private final PlatformOrganizationReader reader;
  private final OrganizationRepository repository;
  private final EventIdGenerator eventIdGenerator;
  private final ClockProvider clockProvider;
  private final DomainEventPublisher publisher;
  private final PlatformAuditTrail auditTrail;

  public PlatformOrganizationAction(
      PlatformOrganizationReader reader,
      OrganizationRepository repository,
      EventIdGenerator eventIdGenerator,
      ClockProvider clockProvider,
      DomainEventPublisher publisher,
      PlatformAuditTrail auditTrail
  ) {
    this.reader = Objects.requireNonNull(reader);
    this.repository = Objects.requireNonNull(repository);
    this.eventIdGenerator = Objects.requireNonNull(eventIdGenerator);
    this.clockProvider = Objects.requireNonNull(clockProvider);
    this.publisher = Objects.requireNonNull(publisher);
    this.auditTrail = Objects.requireNonNull(auditTrail);
  }

  @FunctionalInterface
  interface Transition {

    void apply(Organization organization, UUID eventId, Instant occurredAt);
  }

  PlatformActionResult run(
      UUID organizationId,
      UUID actorId,
      PlatformAuditEntry.Action action,
      Reason reason,
      Transition transition
  ) {
    return run(organizationId, null, actorId, action, reason, transition);
  }

  /** {@code storeId} only tells the trace which store was concerned. */
  PlatformActionResult run(
      UUID organizationId,
      UUID storeId,
      UUID actorId,
      PlatformAuditEntry.Action action,
      Reason reason,
      Transition transition
  ) {
    Objects.requireNonNull(organizationId, "Organization id cannot be null");
    Objects.requireNonNull(actorId, "Actor id cannot be null");
    TenantId tenantId = reader.tenantOf(organizationId).orElseThrow(
        () -> new OrganizationNotFoundException(organizationId));
    Organization organization = repository
        .findById(tenantId, new OrganizationId(organizationId))
        .orElseThrow(() -> new OrganizationNotFoundException(organizationId));

    Instant now = clockProvider.now();
    transition.apply(organization, eventIdGenerator.generate(), now);
    repository.save(organization);
    auditTrail.append(new PlatformAuditEntry(
        now, actorId, action, organizationId, storeId, tenantId, reason));
    publisher.publish(organization.pullDomainEvents());

    return new PlatformActionResult(
        organizationId, organization.status().name(), now);
  }
}
