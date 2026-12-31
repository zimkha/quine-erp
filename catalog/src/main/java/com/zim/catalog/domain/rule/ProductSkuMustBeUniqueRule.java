package com.zim.catalog.domain.rule;

import com.zim.shared.domain.BusinessRule;

public record ProductSkuMustBeUniqueRule(boolean alreadyExists)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return alreadyExists;
  }

  @Override
  public String code() {
    return "PRODUCT_SKU_ALREADY_EXISTS";
  }

  @Override
  public String message() {
    return "A product with this SKU already exists";
  }
}
