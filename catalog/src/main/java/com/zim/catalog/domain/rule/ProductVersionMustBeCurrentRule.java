package com.zim.catalog.domain.rule;

import com.zim.shared.domain.BusinessRule;

public record ProductVersionMustBeCurrentRule(long currentVersion, long expectedVersion)
    implements BusinessRule {

  @Override
  public boolean isBroken() {
    return currentVersion != expectedVersion;
  }

  @Override
  public String code() {
    return "CONCURRENT_MODIFICATION";
  }

  @Override
  public String message() {
    return "The resource was modified by another request; reload it and retry";
  }
}
