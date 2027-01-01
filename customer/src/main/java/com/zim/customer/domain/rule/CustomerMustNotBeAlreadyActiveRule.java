package com.zim.customer.domain.rule;

import com.zim.customer.domain.model.CustomerStatus;
import com.zim.shared.domain.BusinessRule;

public record CustomerMustNotBeAlreadyActiveRule(CustomerStatus status)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return status == CustomerStatus.ACTIVE;
  }

  @Override
  public String code() {
    return "CUSTOMER_ALREADY_ACTIVE";
  }

  @Override
  public String message() {
    return "The customer is already active";
  }
}
