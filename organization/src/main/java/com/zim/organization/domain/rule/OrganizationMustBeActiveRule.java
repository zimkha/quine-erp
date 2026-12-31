package com.zim.organization.domain.rule;

import com.zim.organization.domain.model.OrganizationStatus;
import com.zim.shared.domain.BusinessRule;

import java.util.Objects;

/**
 * Other modules work for a tenant (accounts, catalog) only once its
 * organization has been validated and while it is still open.
 */
public record OrganizationMustBeActiveRule(
    OrganizationStatus currentStatus
) implements BusinessRule {

  public OrganizationMustBeActiveRule {
    Objects.requireNonNull(currentStatus, "Current status cannot be null");
  }

  @Override
  public boolean isBroken() {
    return currentStatus != OrganizationStatus.ACTIVE;
  }

  @Override
  public String code() {
    return switch (currentStatus) {
      case PENDING_ACTIVATION -> "ORGANIZATION_PENDING_VALIDATION";
      case SUSPENDED -> "ORGANIZATION_SUSPENDED";
      case CLOSED -> "ORGANIZATION_CLOSED";
      case REJECTED -> "ORGANIZATION_REJECTED";
      case ACTIVE -> "ORGANIZATION_ACTIVE";
    };
  }

  @Override
  public String message() {
    return "The organization is not active";
  }
}
