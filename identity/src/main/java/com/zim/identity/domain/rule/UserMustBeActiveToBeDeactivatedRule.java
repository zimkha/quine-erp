package com.zim.identity.domain.rule;

import com.zim.shared.domain.BusinessRule;

public record UserMustBeActiveToBeDeactivatedRule(boolean active) implements BusinessRule {

  @Override
  public boolean isBroken() {
    return !active;
  }

  @Override
  public String code() {
    return "USER_ALREADY_INACTIVE";
  }

  @Override
  public String message() {
    return "User is already inactive";
  }
}
