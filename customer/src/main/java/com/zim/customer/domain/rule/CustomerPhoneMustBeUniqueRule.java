package com.zim.customer.domain.rule;

import com.zim.shared.domain.BusinessRule;

public record CustomerPhoneMustBeUniqueRule(boolean alreadyExists)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return alreadyExists;
  }

  @Override
  public String code() {
    return "CUSTOMER_PHONE_ALREADY_EXISTS";
  }

  @Override
  public String message() {
    return "A customer with this phone number already exists";
  }
}
