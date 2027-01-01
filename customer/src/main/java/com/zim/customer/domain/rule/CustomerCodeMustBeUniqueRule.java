package com.zim.customer.domain.rule;

import com.zim.shared.domain.BusinessRule;

public record CustomerCodeMustBeUniqueRule(boolean alreadyExists)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return alreadyExists;
  }

  @Override
  public String code() {
    return "CUSTOMER_CODE_ALREADY_EXISTS";
  }

  @Override
  public String message() {
    return "A customer with this code already exists";
  }
}
