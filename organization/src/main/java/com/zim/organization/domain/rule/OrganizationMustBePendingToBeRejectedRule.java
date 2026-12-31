package com.zim.organization.domain.rule;

import com.zim.organization.domain.model.OrganizationStatus;
import com.zim.shared.domain.BusinessRule;

import java.util.Objects;

/** Only a registration still waiting for validation can be refused. */
public record OrganizationMustBePendingToBeRejectedRule(
    OrganizationStatus currentStatus
) implements BusinessRule {

  public OrganizationMustBePendingToBeRejectedRule {
    Objects.requireNonNull(currentStatus, "Current status cannot be null");
  }

  @Override
  public boolean isBroken() {
    return currentStatus != OrganizationStatus.PENDING_ACTIVATION;
  }

  @Override
  public String code() {
    return switch (currentStatus) {
      case REJECTED -> "ORGANIZATION_ALREADY_REJECTED";
      default -> "ORGANIZATION_CANNOT_BE_REJECTED";
    };
  }

  @Override
  public String message() {
    return switch (currentStatus) {
      case REJECTED -> "Organization is already rejected";
      default -> "Organization cannot be rejected from status '%s'"
          .formatted(currentStatus);
    };
  }
}
