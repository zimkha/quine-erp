package com.zim.identity.application.handler;

import com.zim.identity.application.command.DeactivateUserCommand;
import com.zim.identity.application.port.UserAdministration;
import com.zim.identity.domain.rule.OwnerAccountIsUntouchableRule;
import com.zim.identity.domain.rule.UserMustBeActiveToBeDeactivatedRule;
import com.zim.identity.domain.valueobject.UserId;

import java.util.Objects;

public class DeactivateUserHandler {

  private final UserAccountChange change;

  public DeactivateUserHandler(UserAccountChange change) {
    this.change = Objects.requireNonNull(change);
  }

  public void handle(DeactivateUserCommand command) {
    Objects.requireNonNull(command, "Command cannot be null");
    UserId userId = new UserId(command.userId());
    UserAdministration.Account account =
        change.load(command.tenantId(), userId);

    change.check(command.tenantId(),
        new OwnerAccountIsUntouchableRule(
            account.role(), "OWNER_CANNOT_BE_DEACTIVATED"),
        new UserMustBeActiveToBeDeactivatedRule(account.active()));

    if (!change.users().setActive(command.tenantId(), userId, false)) {
      // Another request got there first.
      change.refuse(new UserMustBeActiveToBeDeactivatedRule(false));
    }
  }
}
