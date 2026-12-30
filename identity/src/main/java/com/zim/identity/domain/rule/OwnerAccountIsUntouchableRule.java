package com.zim.identity.domain.rule;

import com.zim.identity.domain.valueobject.Role;
import com.zim.shared.domain.BusinessRule;

public record OwnerAccountIsUntouchableRule(Role role, String code) implements BusinessRule {

  @Override
  public boolean isBroken() {
    return role == Role.OWNER;
  }

  @Override
  public String message() {
    return "The owner's account cannot be changed";
  }
}
