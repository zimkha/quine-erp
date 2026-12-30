package com.zim.organization.application.handler;

import com.zim.organization.application.exception.OrganizationNotFoundException;
import com.zim.organization.application.port.PlatformAuditEntry;
import com.zim.organization.application.port.PlatformOrganizationReader;
import com.zim.organization.domain.model.Organization;
import com.zim.organization.domain.model.OrganizationStatus;
import com.zim.organization.domain.repository.OrganizationRepository;
import com.zim.organization.domain.valueobject.Reason;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlatformOrganizationActionTest {

  private static final UUID ID = UUID.randomUUID();
  private static final UUID ADMIN = UUID.randomUUID();
  private static final TenantId TENANT = new TenantId(UUID.randomUUID());

  private final Organization organization = mock(Organization.class);
  private final OrganizationRepository repository =
      mock(OrganizationRepository.class);
  private final PlatformOrganizationReader reader =
      mock(PlatformOrganizationReader.class);
  private final List<PlatformAuditEntry> trail = new ArrayList<>();
  private final PlatformOrganizationAction action = new PlatformOrganizationAction(
      reader, repository, UUID::randomUUID, Instant::now, events -> { }, trail::add);

  @Test
  void shouldTraceWhoDidWhatAndWhy() {
    known();
    when(organization.status()).thenReturn(OrganizationStatus.SUSPENDED);
    Reason reason = new Reason("  unpaid invoices  ");

    new PlatformSuspendOrganizationHandler(action).handle(ID, ADMIN, reason);

    InOrder order = inOrder(organization, repository);
    order.verify(organization).suspend(any(), any());
    order.verify(repository).save(organization);
    assertThat(trail).singleElement().satisfies(entry -> {
      assertThat(entry.actorId()).isEqualTo(ADMIN);
      assertThat(entry.action()).isEqualTo(PlatformAuditEntry.Action.SUSPENDED);
      assertThat(entry.tenantId()).isEqualTo(TENANT);
      assertThat(entry.reason().value()).isEqualTo("unpaid invoices");
    });
    assertThat(reason.toString()).doesNotContain("unpaid");
  }

  @Test
  void shouldLeaveNoTraceWhenTheActionIsRefused() {
    known();
    doThrow(BusinessRuleViolationException.class)
        .when(organization).reinstate(any(), any());

    assertThatThrownBy(() ->
        new PlatformReinstateOrganizationHandler(action).handle(ID, ADMIN))
        .isInstanceOf(BusinessRuleViolationException.class);

    verify(repository, never()).save(any());
    assertThat(trail).isEmpty();
  }

  @Test
  void shouldTraceWhichStoreWasReactivated() {
    known();
    when(organization.status()).thenReturn(OrganizationStatus.ACTIVE);
    UUID storeId = UUID.randomUUID();

    new PlatformReactivateStoreHandler(action).handle(ID, storeId, ADMIN);

    verify(organization).reactivateStore(any(), any(), any());
    assertThat(trail).singleElement().satisfies(entry -> {
      assertThat(entry.action())
          .isEqualTo(PlatformAuditEntry.Action.STORE_REACTIVATED);
      assertThat(entry.storeId()).isEqualTo(storeId);
    });
  }

  @Test
  void shouldNotFindAnUnknownOrganization() {
    assertThatThrownBy(() -> new PlatformRejectOrganizationHandler(action)
        .handle(ID, ADMIN, new Reason("no")))
        .isInstanceOf(OrganizationNotFoundException.class);
    assertThat(trail).isEmpty();
  }

  private void known() {
    when(reader.tenantOf(ID)).thenReturn(Optional.of(TENANT));
    when(repository.findById(any(), any())).thenReturn(Optional.of(organization));
  }
}
