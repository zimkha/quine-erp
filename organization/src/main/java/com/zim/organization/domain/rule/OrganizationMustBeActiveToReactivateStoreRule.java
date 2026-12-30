package com.zim.organization.domain.rule;

import com.zim.organization.domain.model.OrganizationStatus;
import com.zim.shared.domain.BusinessRule;

import java.util.Objects;

public record OrganizationMustBeActiveToReactivateStoreRule(
    OrganizationStatus currentStatus
) implements BusinessRule {

  public OrganizationMustBeActiveToReactivateStoreRule {
    Objects.requireNonNull(currentStatus, "Current status cannot be null");
  }

  @Override
  public boolean isBroken() {
    return currentStatus != OrganizationStatus.ACTIVE;
  }

  @Override
  public String code() {
    return "ORGANIZATION_MUST_BE_ACTIVE_TO_REACTIVATE_STORE";
  }

  @Override
  public String message() {
    return "Organization must be active to reactivate a store";
  }
}
