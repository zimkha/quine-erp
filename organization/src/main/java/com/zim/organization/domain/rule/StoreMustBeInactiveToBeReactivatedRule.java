package com.zim.organization.domain.rule;

import com.zim.organization.domain.model.Store;
import com.zim.shared.domain.BusinessRule;

import java.util.Objects;

public record StoreMustBeInactiveToBeReactivatedRule(Store store)
    implements BusinessRule {

  public StoreMustBeInactiveToBeReactivatedRule {
    Objects.requireNonNull(store, "Store cannot be null");
  }

  @Override
  public boolean isBroken() {
    return store.isActive();
  }

  @Override
  public String code() {
    return "STORE_ALREADY_ACTIVE";
  }

  @Override
  public String message() {
    return "Store is already active";
  }
}
