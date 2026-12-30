package com.zim.identity.domain.rule;

import com.zim.shared.domain.BusinessRule;

public record UserMustBeInactiveToBeReactivatedRule(boolean active) implements BusinessRule {

  @Override
  public boolean isBroken() {
    return active;
  }

  @Override
  public String code() {
    return "USER_ALREADY_ACTIVE";
  }

  @Override
  public String message() {
    return "User is already active";
  }
}
