package com.zim.customer.domain.rule;

import com.zim.customer.domain.model.CustomerStatus;
import com.zim.shared.domain.BusinessRule;

public record CustomerMustNotBeAlreadyInactiveRule(CustomerStatus status)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return status == CustomerStatus.INACTIVE;
  }

  @Override
  public String code() {
    return "CUSTOMER_ALREADY_INACTIVE";
  }

  @Override
  public String message() {
    return "The customer is already inactive";
  }
}
