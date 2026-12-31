package com.zim.identity.application.handler;

import com.zim.identity.application.port.UserAdministration;
import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.application.command.AttachUserToStoreCommand;
import com.zim.identity.application.exception.UserNotFoundException;
import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.application.port.StoreSnapshot;
import com.zim.identity.domain.valueobject.StoreMembershipId;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.identity.testing.InMemoryMemberships;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.shared.store.StoreNotFoundException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AttachUserToStoreHandlerTest {

  private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");

  private final TenantId tenant = TenantId.generate();
  private final UserId user = UserId.generate();
  private boolean userActive = true;
  private final InMemoryMemberships memberships = new InMemoryMemberships();
  private final Stores stores = new Stores();
  private final AttachUserToStoreHandler handler = new AttachUserToStoreHandler(
      new OneUser(),
      memberships,
      stores,
      () -> new StoreMembershipId(UUID.randomUUID()),
      () -> NOW,
      tenant -> { }
  );

  @Test
  void shouldAttachTheUserToSeveralStoresOfTheirTenant() {
    StoreId first = stores.add(tenant, true);
    StoreId second = stores.add(tenant, true);

    attach(tenant, user, first);
    attach(tenant, user, second);

    assertThat(memberships.findAllByUser(tenant, user))
        .extracting("storeId")
        .containsExactly(first, second);
  }

  @Test
  void shouldRefuseUnknownForeignAndInactiveStoresTheSameWay() {
    StoreId foreign = stores.add(TenantId.generate(), true);
    StoreId inactive = stores.add(tenant, false);

    for (StoreId store : List.of(StoreId.generate(), foreign, inactive)) {
      assertThatThrownBy(() -> attach(tenant, user, store))
          .isInstanceOf(StoreNotFoundException.class)
          .hasMessage("Store not found");
    }
    assertThat(memberships.saved).isEmpty();
  }

  @Test
  void shouldRefuseAUserOfAnotherTenantOrUnknown() {
    TenantId other = TenantId.generate();
    StoreId otherStore = stores.add(other, true);

    assertThatThrownBy(() -> attach(other, user, otherStore))
        .isInstanceOf(UserNotFoundException.class);
    assertThatThrownBy(() -> attach(other, UserId.generate(), otherStore))
        .isInstanceOf(UserNotFoundException.class);
    assertThat(memberships.saved).isEmpty();
  }

  @Test
  void shouldRefuseToAttachTwice() {
    StoreId store = stores.add(tenant, true);
    attach(tenant, user, store);

    assertThatThrownBy(() -> attach(tenant, user, store))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code")
        .isEqualTo("USER_ALREADY_ATTACHED_TO_STORE");
    assertThat(memberships.saved).hasSize(1);
  }

  private void attach(TenantId tenantId, UserId userId, StoreId storeId) {
    handler.handle(new AttachUserToStoreCommand(
        tenantId, userId.value(), storeId.value()
    ));
  }

  private static final class Stores implements StoreDirectory {

    private final Map<StoreId, TenantId> tenants = new HashMap<>();
    private final Map<StoreId, StoreSnapshot> snapshots = new HashMap<>();

    StoreId add(TenantId tenantId, boolean active) {
      StoreId id = StoreId.generate();
      tenants.put(id, tenantId);
      snapshots.put(id, new StoreSnapshot(id, "CODE", "Name", active));
      return id;
    }

    @Override
    public Optional<StoreSnapshot> find(TenantId tenantId, StoreId storeId) {
      return Optional.ofNullable(snapshots.get(storeId))
          .filter(store -> tenantId.equals(tenants.get(storeId)));
    }

    @Override
    public List<StoreSnapshot> findAll(
        TenantId tenantId,
        Collection<StoreId> storeIds
    ) {
      return storeIds.stream()
          .map(id -> find(tenantId, id).orElse(null))
          .filter(Objects::nonNull)
          .toList();
    }
  }

  private final class OneUser implements UserAdministration {

    @Override
    public Optional<Account> find(TenantId tenantId, UserId userId) {
      return tenant.equals(tenantId) && user.equals(userId)
          ? Optional.of(new Account(Role.STAFF, userActive))
          : Optional.empty();
    }

    @Override
    public boolean setActive(TenantId tenantId, UserId userId, boolean active) {
      throw new UnsupportedOperationException();
    }

    @Override
    public boolean setRole(TenantId tenantId, UserId userId, Role role) {
      throw new UnsupportedOperationException();
    }
  }

  @Test
  void shouldAttachNoStoreToADeactivatedUser() {
    userActive = false;
    StoreId store = stores.add(tenant, true);

    assertThatThrownBy(() -> attach(tenant, user, store))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code")
        .isEqualTo("USER_INACTIVE");
    assertThat(memberships.findAllByUser(tenant, user)).isEmpty();
  }
}
