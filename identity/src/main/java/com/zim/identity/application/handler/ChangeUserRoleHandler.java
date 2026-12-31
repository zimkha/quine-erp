package com.zim.identity.application.handler;

import com.zim.identity.application.command.ChangeUserRoleCommand;
import com.zim.identity.application.port.UserAdministration;
import com.zim.identity.domain.rule.OwnerAccountIsUntouchableRule;
import com.zim.identity.domain.rule.UserRoleMustChangeRule;
import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.domain.valueobject.UserId;

import java.util.Objects;

public class ChangeUserRoleHandler {

  private final UserAccountChange change;

  public ChangeUserRoleHandler(UserAccountChange change) {
    this.change = Objects.requireNonNull(change);
  }

  public Role handle(ChangeUserRoleCommand command) {
    Objects.requireNonNull(command, "Command cannot be null");
    UserId userId = new UserId(command.userId());
    UserAdministration.Account account =
        change.load(command.tenantId(), userId);
    Role role = Role.parseAssignable(command.role());

    change.check(command.tenantId(),
        new OwnerAccountIsUntouchableRule(
            account.role(), "OWNER_ROLE_CANNOT_BE_CHANGED"),
        new UserRoleMustChangeRule(account.role(), role));

    if (!change.users().setRole(command.tenantId(), userId, role)) {
      // Another request got there first.
      change.refuse(new UserRoleMustChangeRule(role, role));
    }
    return role;
  }
}
