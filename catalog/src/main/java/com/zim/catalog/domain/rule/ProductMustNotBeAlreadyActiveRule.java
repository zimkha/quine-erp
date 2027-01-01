package com.zim.catalog.domain.rule;

import com.zim.catalog.domain.model.ProductStatus;
import com.zim.shared.domain.BusinessRule;

public record ProductMustNotBeAlreadyActiveRule(ProductStatus status)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return status == ProductStatus.ACTIVE;
  }

  @Override
  public String code() {
    return "PRODUCT_ALREADY_ACTIVE";
  }

  @Override
  public String message() {
    return "The product is already active";
  }
}
