package com.zim.catalog.domain.rule;

import com.zim.shared.domain.BusinessRule;

public record ProductDetailsMustChangeRule(boolean unchanged)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return unchanged;
  }

  @Override
  public String code() {
    return "PRODUCT_ALREADY_UP_TO_DATE";
  }

  @Override
  public String message() {
    return "The product already has these values";
  }
}
