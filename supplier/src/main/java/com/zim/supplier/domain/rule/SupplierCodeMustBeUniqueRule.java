package com.zim.supplier.domain.rule;

import com.zim.shared.domain.BusinessRule;

public record SupplierCodeMustBeUniqueRule(boolean alreadyExists)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return alreadyExists;
  }

  @Override
  public String code() {
    return "SUPPLIER_CODE_ALREADY_EXISTS";
  }

  @Override
  public String message() {
    return "A supplier with this code already exists";
  }
}
