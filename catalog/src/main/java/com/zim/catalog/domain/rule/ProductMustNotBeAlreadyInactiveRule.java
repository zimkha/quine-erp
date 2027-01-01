package com.zim.catalog.domain.rule;

import com.zim.catalog.domain.model.ProductStatus;
import com.zim.shared.domain.BusinessRule;

public record ProductMustNotBeAlreadyInactiveRule(ProductStatus status)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return status == ProductStatus.INACTIVE;
  }

  @Override
  public String code() {
    return "PRODUCT_ALREADY_INACTIVE";
  }

  @Override
  public String message() {
    return "The product is already inactive";
  }
}
