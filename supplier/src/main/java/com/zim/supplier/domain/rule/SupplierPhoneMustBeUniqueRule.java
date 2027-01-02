package com.zim.supplier.domain.rule;

import com.zim.shared.domain.BusinessRule;

public record SupplierPhoneMustBeUniqueRule(boolean alreadyExists)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return alreadyExists;
  }

  @Override
  public String code() {
    return "SUPPLIER_PHONE_ALREADY_EXISTS";
  }

  @Override
  public String message() {
    return "A supplier with this phone number already exists";
  }
}
