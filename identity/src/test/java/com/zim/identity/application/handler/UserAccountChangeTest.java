package com.zim.identity.application.handler;

import com.zim.identity.application.command.ChangeUserRoleCommand;
import com.zim.identity.application.command.DeactivateUserCommand;
import com.zim.identity.application.command.ReactivateUserCommand;
import com.zim.identity.application.exception.UserNotFoundException;
import com.zim.identity.application.port.UserAdministration;
import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserAccountChangeTest {

  private final TenantId tenant = TenantId.generate();
  private final UUID id = UUID.randomUUID();
  private final List<String> writes = new ArrayList<>();
  private UserAdministration.Account account =
      new UserAdministration.Account(Role.STAFF, true);
  private boolean writeSucceeds = true;
  private RuntimeException inactiveOrganization;

  private final UserAccountChange change = new UserAccountChange(
      new UserAdministration() {
        @Override
        public Optional<Account> find(TenantId tenantId, UserId userId) {
          return tenant.equals(tenantId) && userId.value().equals(id)
              ? Optional.of(account) : Optional.empty();
        }

        @Override
        public boolean setActive(TenantId t, UserId u, boolean active) {
          writes.add("active=" + active);
          return writeSucceeds;
        }

        @Override
        public boolean setRole(TenantId t, UserId u, Role role) {
          writes.add("role=" + role);
          return writeSucceeds;
        }
      },
      tenantId -> {
        if (inactiveOrganization != null) {
          throw inactiveOrganization;
        }
      });

  private final ThrowingCallable deactivate = () ->
      new DeactivateUserHandler(change)
          .handle(new DeactivateUserCommand(tenant, id));
  private final ThrowingCallable reactivate = () ->
      new ReactivateUserHandler(change)
          .handle(new ReactivateUserCommand(tenant, id));
  private final ThrowingCallable promote = () ->
      new ChangeUserRoleHandler(change)
          .handle(new ChangeUserRoleCommand(tenant, id, "MANAGER"));

  @Test
  void shouldWriteWhatWasAsked() throws Throwable {
    deactivate.call();
    promote.call();
    account = new UserAdministration.Account(Role.STAFF, false);
    reactivate.call();

    assertThat(writes)
        .containsExactly("active=false", "role=MANAGER", "active=true");
  }

  @Test
  void shouldNotFindAnotherTenantsUser() {
    assertThatThrownBy(() -> new DeactivateUserHandler(change)
        .handle(new DeactivateUserCommand(TenantId.generate(), id)))
        .isInstanceOf(UserNotFoundException.class);
    assertThat(writes).isEmpty();
  }

  @Test
  void shouldChangeNothingWhileTheOrganizationIsNotActive() {
    inactiveOrganization = new IllegalStateException("not active");
    for (ThrowingCallable action : List.of(deactivate, promote)) {
      assertThatThrownBy(action).isSameAs(inactiveOrganization);
    }
    account = new UserAdministration.Account(Role.STAFF, false);
    assertThatThrownBy(reactivate).isSameAs(inactiveOrganization);
    assertThat(writes).isEmpty();
  }

  @Test
  void shouldNeverTouchTheOwner() {
    account = new UserAdministration.Account(Role.OWNER, true);

    refused(deactivate, "OWNER_CANNOT_BE_DEACTIVATED");
    refused(reactivate, "OWNER_CANNOT_BE_REACTIVATED");
    refused(promote, "OWNER_ROLE_CANNOT_BE_CHANGED");
    assertThat(writes).isEmpty();
  }

  @Test
  void shouldRefuseARepeat() {
    refused(reactivate, "USER_ALREADY_ACTIVE");
    account = new UserAdministration.Account(Role.MANAGER, false);
    refused(deactivate, "USER_ALREADY_INACTIVE");
    refused(promote, "USER_ALREADY_HAS_ROLE");
    assertThat(writes).isEmpty();
  }

  /** Another request wrote between the read and the write. */
  @Test
  void shouldRefuseTheLoserOfARace() {
    writeSucceeds = false;

    refused(deactivate, "USER_ALREADY_INACTIVE");
    refused(promote, "USER_ALREADY_HAS_ROLE");
    account = new UserAdministration.Account(Role.STAFF, false);
    refused(reactivate, "USER_ALREADY_ACTIVE");
  }

  private static void refused(ThrowingCallable action, String code) {
    assertThatThrownBy(action)
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code")
        .isEqualTo(code);
  }
}
