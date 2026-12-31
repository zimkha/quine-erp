package com.zim.identity.application.handler;

import com.zim.identity.application.command.CreateOwnerCommand;
import com.zim.identity.application.result.CreateOwnerResult;
import com.zim.identity.domain.exception.InvalidValueException;
import com.zim.identity.domain.model.User;
import com.zim.identity.domain.repository.UserRepository;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.testing.RecordingAccounts;
import com.zim.identity.domain.valueobject.StoreMembershipId;
import com.zim.identity.testing.InMemoryMemberships;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CreateOwnerHandlerTest {

  private static final Instant NOW = Instant.parse("2026-10-02T10:00:00Z");
  private static final String PASSWORD = "S3cret-Passw0rd!";

  private final InMemoryUsers users = new InMemoryUsers();
  private final InMemoryMemberships memberships = new InMemoryMemberships();
  private final StoreId headquarters = StoreId.generate();
  private final RecordingAccounts accounts = new RecordingAccounts();
  private CreateOwnerHandler handler;
  private TenantId tenant;

  @BeforeEach
  void setUp() {
    tenant = TenantId.generate();
    handler = new CreateOwnerHandler(
        users,
        accounts,
        () -> new UserId(UUID.randomUUID()),
        () -> NOW,
        memberships,
        () -> new StoreMembershipId(UUID.randomUUID())
    );
  }

  @Test
  void shouldCreateAndSaveTheOwner() {
    CreateOwnerResult result = handler.handle(
        new CreateOwnerCommand(tenant, headquarters, "  Awa@Example.com ", PASSWORD)
    );

    assertThat(result.tenantId()).isEqualTo(tenant.value());
    assertThat(result.email()).isEqualTo("awa@example.com");
    assertThat(result.createdAt()).isEqualTo(NOW);
    assertThat(users.saved).hasSize(1);
    assertThat(users.saved.get(0).isOwner()).isTrue();
  }

  @Test
  void shouldAttachTheOwnerToTheHeadquarters() {
    CreateOwnerResult result = handler.handle(
        new CreateOwnerCommand(tenant, headquarters, "a@b.com", PASSWORD)
    );

    assertThat(memberships.saved).singleElement().satisfies(membership -> {
      assertThat(membership.userId().value()).isEqualTo(result.userId());
      assertThat(membership.tenantId()).isEqualTo(tenant);
      assertThat(membership.storeId()).isEqualTo(headquarters);
      assertThat(membership.attachedAt()).isEqualTo(NOW);
    });
  }

  @Test
  void shouldAttachNothingWhenTheOwnerIsRefused() {
    assertThatThrownBy(() -> handler.handle(
        new CreateOwnerCommand(tenant, headquarters, "a@b.com", "short")
    )).isInstanceOf(InvalidValueException.class);
    assertThat(memberships.saved).isEmpty();
  }

  @Test
  void shouldLinkTheOwnerToTheAccountCreatedForThem() {
    handler.handle(
        new CreateOwnerCommand(tenant, headquarters, "a@b.com", PASSWORD)
    );

    assertThat(users.saved.get(0).subject())
        .isEqualTo(accounts.created.get(0));
  }

  /** Rules run first, so that no account is created only to be deleted. */
  @Test
  void shouldCreateNoAccountWhenARuleRefuses() {
    handler.handle(
        new CreateOwnerCommand(tenant, headquarters, "a@b.com", PASSWORD)
    );

    assertThatThrownBy(() -> handler.handle(new CreateOwnerCommand(
        TenantId.generate(), headquarters, "a@b.com", PASSWORD
    ))).isInstanceOf(BusinessRuleViolationException.class);
    assertThatThrownBy(() -> handler.handle(new CreateOwnerCommand(
        tenant, headquarters, "other@b.com", PASSWORD
    ))).isInstanceOf(BusinessRuleViolationException.class);

    assertThat(accounts.created).hasSize(1);
  }

  @Test
  void shouldRejectAnEmailAlreadyUsedWhateverItsCase() {
    handler.handle(new CreateOwnerCommand(tenant, headquarters, "a@b.com", PASSWORD));

    assertThatThrownBy(() -> handler.handle(
        new CreateOwnerCommand(TenantId.generate(), headquarters, "A@B.COM", PASSWORD)
    ))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code")
        .isEqualTo("EMAIL_ALREADY_EXISTS");
    assertThat(users.saved).hasSize(1);
  }

  @Test
  void shouldRejectASecondOwnerForTheSameTenant() {
    handler.handle(new CreateOwnerCommand(tenant, headquarters, "a@b.com", PASSWORD));

    assertThatThrownBy(() -> handler.handle(
        new CreateOwnerCommand(tenant, headquarters, "other@b.com", PASSWORD)
    ))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code")
        .isEqualTo("TENANT_ALREADY_HAS_OWNER");
    assertThat(users.saved).hasSize(1);
  }

  @Test
  void shouldSaveNothingWhenTheEmailIsInvalid() {
    assertThatThrownBy(() -> handler.handle(
        new CreateOwnerCommand(tenant, headquarters, "not-an-email", PASSWORD)
    )).isInstanceOf(InvalidValueException.class);
    assertThat(users.saved).isEmpty();
  }

  @Test
  void shouldSaveNothingWhenThePasswordIsTooShort() {
    assertThatThrownBy(() -> handler.handle(
        new CreateOwnerCommand(tenant, headquarters, "a@b.com", "short")
    )).isInstanceOf(InvalidValueException.class);
    assertThat(users.saved).isEmpty();
  }

  @Test
  void shouldNeverLeakThePasswordInAnError() {
    Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
        () -> handler.handle(new CreateOwnerCommand(tenant, headquarters, "bad", PASSWORD))
    );

    assertThat(thrown).isNotNull();
    assertThat(String.valueOf(thrown.getMessage())).doesNotContain(PASSWORD);
  }

  private static final class InMemoryUsers implements UserRepository {

    final List<User> saved = new ArrayList<>();

    @Override
    public void save(User user) {
      saved.add(user);
    }

    @Override
    public boolean existsByEmail(Email email) {
      return saved.stream().anyMatch(user -> user.email().equals(email));
    }

    @Override
    public Optional<User> findBySubject(IdentitySubject subject) {
      return saved.stream()
          .filter(user -> user.subject().equals(subject)).findFirst();
    }

    @Override
    public boolean existsById(TenantId tenantId, UserId userId) {
      return saved.stream().anyMatch(
          user -> user.id().equals(userId) && user.tenantId().equals(tenantId)
      );
    }

    @Override
    public boolean existsOwnerByTenantId(TenantId tenantId) {
      return saved.stream().anyMatch(
          user -> user.isOwner() && user.tenantId().equals(tenantId)
      );
    }

    @Override
    public Optional<User> findByEmail(Email email) {
      return saved.stream().filter(user -> user.email().equals(email)).findFirst();
    }
  }
}
