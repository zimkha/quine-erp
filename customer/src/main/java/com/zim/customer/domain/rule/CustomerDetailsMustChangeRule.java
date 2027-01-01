package com.zim.customer.domain.rule;

import com.zim.shared.domain.BusinessRule;

public record CustomerDetailsMustChangeRule(boolean unchanged)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return unchanged;
  }

  @Override
  public String code() {
    return "CUSTOMER_ALREADY_UP_TO_DATE";
  }

  @Override
  public String message() {
    return "The customer already has these values";
  }
}
