package com.zim.identity.application.handler;

import com.zim.identity.application.command.CreateUserCommand;
import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.application.port.StoreSnapshot;
import com.zim.identity.domain.model.User;
import com.zim.identity.domain.repository.UserRepository;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.domain.valueobject.StoreMembershipId;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.identity.testing.InMemoryMemberships;
import com.zim.identity.testing.RecordingAccounts;
import com.zim.shared.domain.BusinessRule;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.shared.store.StoreNotFoundException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CreateUserHandlerTest {

  private final TenantId tenant = TenantId.generate();
  private final StoreId store = StoreId.generate();
  private final UserRepository users = mock(UserRepository.class);
  private final RecordingAccounts accounts = new RecordingAccounts();
  private final InMemoryMemberships memberships = new InMemoryMemberships();
  private final StoreDirectory directory = mock(StoreDirectory.class);
  private BusinessRuleViolationException inactive;
  private final CreateUserHandler handler = new CreateUserHandler(
      users, accounts, () -> UserId.generate(), Instant::now, memberships,
      () -> new StoreMembershipId(UUID.randomUUID()), directory,
      tenantId -> {
        if (inactive != null) {
          throw inactive;
        }
      });

  @Test
  void shouldCreateTheAccountTheUserAndTheMemberships() {
    when(directory.findAll(eq(tenant), any())).thenReturn(
        List.of(new StoreSnapshot(store, "A", "A", true)));

    var result = handler.handle(command("STAFF", List.of(store.value())));

    ArgumentCaptor<User> user = ArgumentCaptor.forClass(User.class);
    verify(users).save(user.capture());
    assertThat(user.getValue().role()).isEqualTo(Role.STAFF);
    assertThat(user.getValue().tenantId()).isEqualTo(tenant);
    assertThat(user.getValue().subject()).isEqualTo(accounts.created.get(0));
    assertThat(memberships.saved).singleElement()
        .satisfies(m -> assertThat(m.storeId()).isEqualTo(store));
    assertThat(result.userId()).isEqualTo(user.getValue().id().value());
  }

  @Test
  void shouldRefuseAStoreThatIsNotAnActiveOneOfTheTenant() {
    when(directory.findAll(eq(tenant), any())).thenReturn(List.of());

    assertThatThrownBy(
        () -> handler.handle(command("STAFF", List.of(store.value()))))
        .isInstanceOf(StoreNotFoundException.class);
    assertThat(accounts.created).isEmpty();
  }

  @Test
  void shouldRefuseToCreateAnOwnerOrAnUnknownRole() {
    for (String role : List.of("OWNER", "ADMIN", "staff")) {
      assertThatThrownBy(() -> handler.handle(command(role, List.of())))
          .extracting("code").isEqualTo("INVALID_ROLE");
    }
    assertThat(accounts.created).isEmpty();
  }

  @Test
  void shouldRefuseATakenEmailBeforeCreatingAnAccount() {
    when(users.existsByEmail(new Email("new@example.com"))).thenReturn(true);

    assertThatThrownBy(() -> handler.handle(command("STAFF", List.of())))
        .extracting("code").isEqualTo("EMAIL_ALREADY_EXISTS");
    assertThat(accounts.created).isEmpty();
  }

  @Test
  void shouldCreateNoAccountWhileTheOrganizationIsNotActive() {
    inactive = new BusinessRuleViolationException(new BusinessRule() {
      @Override
      public boolean isBroken() {
        return true;
      }

      @Override
      public String code() {
        return "ORGANIZATION_PENDING_VALIDATION";
      }

      @Override
      public String message() {
        return "pending";
      }
    });

    assertThatThrownBy(() -> handler.handle(command("STAFF", List.of())))
        .isSameAs(inactive);
    assertThat(accounts.created).isEmpty();
  }

  private CreateUserCommand command(String role, List<UUID> stores) {
    return new CreateUserCommand(
        tenant, "new@example.com", "not-a-real-password-1", role, stores);
  }
}
