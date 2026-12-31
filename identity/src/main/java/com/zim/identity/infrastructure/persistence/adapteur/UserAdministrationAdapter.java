package com.zim.identity.infrastructure.persistence.adapteur;

import com.zim.identity.application.port.UserAdministration;
import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.identity.infrastructure.persistence.repository.SpringDataUserRepository;
import com.zim.shared.domain.TenantId;

import java.util.Objects;
import java.util.Optional;

public final class UserAdministrationAdapter implements UserAdministration {

  private final SpringDataUserRepository users;

  public UserAdministrationAdapter(SpringDataUserRepository users) {
    this.users = Objects.requireNonNull(users);
  }

  @Override
  public Optional<Account> find(TenantId tenantId, UserId userId) {
    return users.findByTenantIdAndId(tenantId.value(), userId.value())
        .map(user -> new Account(
            Role.valueOf(user.getRole()), user.isActive()));
  }

  @Override
  public boolean setActive(TenantId tenantId, UserId userId, boolean active) {
    return users.updateActive(tenantId.value(), userId.value(), active) == 1;
  }

  @Override
  public boolean setRole(TenantId tenantId, UserId userId, Role role) {
    return users.updateRole(tenantId.value(), userId.value(), role.name()) == 1;
  }
}
