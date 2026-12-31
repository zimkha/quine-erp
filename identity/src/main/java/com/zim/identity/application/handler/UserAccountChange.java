package com.zim.identity.application.handler;

import com.zim.identity.application.exception.UserNotFoundException;
import com.zim.identity.application.port.TenantActivity;
import com.zim.identity.application.port.UserAdministration;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.BusinessRule;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;

import java.util.Objects;

/** Steps shared by the changes to an existing account. */
public class UserAccountChange {

  private final UserAdministration users;
  private final TenantActivity tenantActivity;

  public UserAccountChange(
      UserAdministration users,
      TenantActivity tenantActivity
  ) {
    this.users = Objects.requireNonNull(users);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
  }

  UserAdministration users() {
    return users;
  }

  UserAdministration.Account load(TenantId tenantId, UserId userId) {
    return users.find(tenantId, userId)
        .orElseThrow(UserNotFoundException::new);
  }

  /** The organization must be active, then each rule in order. */
  void check(TenantId tenantId, BusinessRule... rules) {
    tenantActivity.requireActive(tenantId);
    for (BusinessRule rule : rules) {
      if (rule.isBroken()) {
        refuse(rule);
      }
    }
  }

  void refuse(BusinessRule rule) {
    throw new BusinessRuleViolationException(rule);
  }
}
