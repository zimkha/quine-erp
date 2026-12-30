package com.zim.identity.domain.rule;

import com.zim.identity.domain.valueobject.Role;
import com.zim.shared.domain.BusinessRule;

public record UserRoleMustChangeRule(Role current, Role requested) implements BusinessRule {

  @Override
  public boolean isBroken() {
    return current == requested;
  }

  @Override
  public String code() {
    return "USER_ALREADY_HAS_ROLE";
  }

  @Override
  public String message() {
    return "User already has this role";
  }
}
