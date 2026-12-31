package com.zim.organization.domain.rule;

import com.zim.organization.domain.model.OrganizationStatus;
import com.zim.shared.domain.BusinessRule;

import java.util.Objects;

/**
 * Creating or attaching users opens accounts on the platform, so the
 * organization must have been validated and still be open.
 */
public record OrganizationMustBeActiveToManageUsersRule(
    OrganizationStatus currentStatus
) implements BusinessRule {

  public OrganizationMustBeActiveToManageUsersRule {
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
    return "Users can only be managed while the organization is active";
  }
}
