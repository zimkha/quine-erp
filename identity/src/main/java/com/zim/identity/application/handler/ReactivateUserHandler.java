package com.zim.identity.application.handler;

import com.zim.identity.application.command.ReactivateUserCommand;
import com.zim.identity.application.port.UserAdministration;
import com.zim.identity.domain.rule.OwnerAccountIsUntouchableRule;
import com.zim.identity.domain.rule.UserMustBeInactiveToBeReactivatedRule;
import com.zim.identity.domain.valueobject.UserId;

import java.util.Objects;

public class ReactivateUserHandler {

  private final UserAccountChange change;

  public ReactivateUserHandler(UserAccountChange change) {
    this.change = Objects.requireNonNull(change);
  }

  public void handle(ReactivateUserCommand command) {
    Objects.requireNonNull(command, "Command cannot be null");
    UserId userId = new UserId(command.userId());
    UserAdministration.Account account =
        change.load(command.tenantId(), userId);

    change.check(command.tenantId(),
        new OwnerAccountIsUntouchableRule(
            account.role(), "OWNER_CANNOT_BE_REACTIVATED"),
        new UserMustBeInactiveToBeReactivatedRule(account.active()));

    if (!change.users().setActive(command.tenantId(), userId, true)) {
      // Another request got there first.
      change.refuse(new UserMustBeInactiveToBeReactivatedRule(true));
    }
  }
}
