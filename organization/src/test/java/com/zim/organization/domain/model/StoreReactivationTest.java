package com.zim.organization.domain.model;

import com.zim.organization.domain.event.StoreReactivated;
import com.zim.organization.domain.valueobject.CurrencyCode;
import com.zim.organization.domain.valueobject.LegalName;
import com.zim.organization.domain.valueobject.OrganizationId;
import com.zim.organization.domain.valueobject.OrganizationName;
import com.zim.organization.domain.valueobject.StoreCode;
import com.zim.organization.domain.valueobject.StoreName;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StoreReactivationTest {

  private final StoreId headquarters = new StoreId(UUID.randomUUID());
  private final StoreId second = new StoreId(UUID.randomUUID());

  @Test
  void shouldReactivateAnInactiveStore() {
    Organization organization = withAnInactiveStore();

    organization.reactivateStore(second, UUID.randomUUID(), Instant.now());

    assertThat(organization.stores()).allMatch(Store::isActive);
    assertThat(organization.domainEvents()).singleElement()
        .isInstanceOf(StoreReactivated.class);
  }

  @Test
  void shouldRefuseAnActiveStoreAndAnUnknownOne() {
    Organization organization = withAnInactiveStore();

    refused(organization, headquarters, "STORE_ALREADY_ACTIVE");
    refused(organization, new StoreId(UUID.randomUUID()),
        "STORE_DOES_NOT_BELONG_TO_ORGANIZATION");
  }

  @ParameterizedTest
  @CsvSource({
      "PENDING_ACTIVATION, ORGANIZATION_PENDING_VALIDATION",
      "SUSPENDED, ORGANIZATION_SUSPENDED",
      "REJECTED, ORGANIZATION_REJECTED",
      "CLOSED, ORGANIZATION_MUST_BE_ACTIVE_TO_REACTIVATE_STORE"
  })
  void shouldRefuseOutsideActiveOrganizations(
      OrganizationStatus status, String code
  ) {
    Organization active = withAnInactiveStore();
    Organization organization = Organization.restore(
        active.id(), active.tenantId(), active.name(), active.legalName(),
        active.currency(), status, active.stores(), active.createdAt(), 0L);

    refused(organization, second, code);
  }

  private static void refused(
      Organization organization, StoreId storeId, String code
  ) {
    assertThatThrownBy(() -> organization.reactivateStore(
        storeId, UUID.randomUUID(), Instant.now()))
        .isInstanceOfSatisfying(BusinessRuleViolationException.class,
            exception -> assertThat(exception.code()).isEqualTo(code));
  }

  private Organization withAnInactiveStore() {
    Organization organization = Organization.register(
        new OrganizationId(UUID.randomUUID()),
        new TenantId(UUID.randomUUID()),
        new OrganizationName("Quincaillerie"),
        new LegalName("Quincaillerie SARL"),
        CurrencyCode.xof(),
        headquarters,
        new StoreCode("HQ-1"),
        new StoreName("Siege"),
        UUID.randomUUID(),
        Instant.now());
    organization.activate(UUID.randomUUID(), Instant.now());
    organization.addStore(second, new StoreCode("S-2"), new StoreName("Second"),
        UUID.randomUUID(), Instant.now());
    organization.deactivateStore(second, UUID.randomUUID(), Instant.now());
    organization.clearDomainEvents();
    return organization;
  }
}
