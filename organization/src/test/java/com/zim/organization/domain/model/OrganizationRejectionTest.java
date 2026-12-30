package com.zim.organization.domain.model;

import com.zim.organization.domain.event.OrganizationRejected;
import com.zim.organization.domain.rule.OrganizationMustBeActiveToBeSuspendedRule;
import com.zim.organization.domain.rule.OrganizationMustBePendingToBeRejectedRule;
import com.zim.organization.domain.valueobject.CurrencyCode;
import com.zim.organization.domain.valueobject.LegalName;
import com.zim.organization.domain.valueobject.OrganizationId;
import com.zim.organization.domain.valueobject.OrganizationName;
import com.zim.organization.domain.valueobject.Reason;
import com.zim.organization.domain.valueobject.StoreCode;
import com.zim.organization.domain.valueobject.StoreName;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrganizationRejectionTest {

  @Test
  void shouldRejectAPendingRegistrationForGood() {
    Organization organization = pending();
    organization.clearDomainEvents();

    organization.reject(UUID.randomUUID(), Instant.now());

    assertThat(organization.status()).isEqualTo(OrganizationStatus.REJECTED);
    assertThat(organization.domainEvents()).singleElement()
        .isInstanceOfSatisfying(OrganizationRejected.class, event ->
            assertThat(event.eventType())
                .isEqualTo("organization.rejected.v1"));
    assertThatThrownBy(() ->
        organization.activate(UUID.randomUUID(), Instant.now()))
        .isInstanceOf(BusinessRuleViolationException.class);
  }

  @ParameterizedTest
  @EnumSource(OrganizationStatus.class)
  void shouldOnlyRejectFromPending(OrganizationStatus status) {
    var rule = new OrganizationMustBePendingToBeRejectedRule(status);

    assertThat(rule.isBroken())
        .isEqualTo(status != OrganizationStatus.PENDING_ACTIVATION);
    assertThat(rule.code()).isEqualTo(status == OrganizationStatus.REJECTED
        ? "ORGANIZATION_ALREADY_REJECTED" : "ORGANIZATION_CANNOT_BE_REJECTED");
  }

  @ParameterizedTest
  @EnumSource(OrganizationStatus.class)
  void shouldOnlySuspendFromActive(OrganizationStatus status) {
    var rule = new OrganizationMustBeActiveToBeSuspendedRule(status);

    assertThat(rule.isBroken()).isEqualTo(status != OrganizationStatus.ACTIVE);
    assertThat(rule.code()).isEqualTo(status == OrganizationStatus.SUSPENDED
        ? "ORGANIZATION_ALREADY_SUSPENDED"
        : "ORGANIZATION_CANNOT_BE_SUSPENDED");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "   ", "\u3000", "a\u0000b"})
  void shouldRefuseAnUnreadableReason(String value) {
    assertThatThrownBy(() -> new Reason(value))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void shouldKeepLineBreaks() {
    assertThat(new Reason("one\ntwo").value()).isEqualTo("one\ntwo");
  }

  private static Organization pending() {
    return Organization.register(
        new OrganizationId(UUID.randomUUID()),
        new TenantId(UUID.randomUUID()),
        new OrganizationName("Quincaillerie"),
        new LegalName("Quincaillerie SARL"),
        CurrencyCode.xof(),
        new StoreId(UUID.randomUUID()),
        new StoreCode("HQ-1"),
        new StoreName("Siege"),
        UUID.randomUUID(),
        Instant.now());
  }
}
