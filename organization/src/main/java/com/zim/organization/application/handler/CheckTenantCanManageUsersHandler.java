package com.zim.organization.application.handler;

import com.zim.organization.application.port.TenantStatusReader;
import com.zim.organization.domain.rule.OrganizationMustBeActiveToManageUsersRule;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;

import java.util.Objects;

/** For other modules (through bootstrap). A tenant with no organization fails. */
public class CheckTenantCanManageUsersHandler {

  private final TenantStatusReader reader;

  public CheckTenantCanManageUsersHandler(TenantStatusReader reader) {
    this.reader = Objects.requireNonNull(reader);
  }

  public void handle(TenantId tenantId) {
    var rule = new OrganizationMustBeActiveToManageUsersRule(
        reader.statusOf(tenantId).orElseThrow(
            () -> new IllegalStateException("Tenant without organization")));
    if (rule.isBroken()) {
      throw new BusinessRuleViolationException(rule);
    }
  }
}
