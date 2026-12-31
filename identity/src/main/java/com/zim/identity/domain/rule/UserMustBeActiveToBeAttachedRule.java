package com.zim.identity.domain.rule;

import com.zim.shared.domain.BusinessRule;

/** Otherwise the access would appear by surprise on reactivation. */
public record UserMustBeActiveToBeAttachedRule(boolean active)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return !active;
  }

  @Override
  public String code() {
    return "USER_INACTIVE";
  }

  @Override
  public String message() {
    return "A deactivated user cannot be attached to a store";
  }
}
