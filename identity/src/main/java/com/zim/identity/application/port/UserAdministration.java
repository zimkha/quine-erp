package com.zim.identity.application.port;

import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.TenantId;

import java.util.Optional;

/**
 * Changes an existing account. Each write touches one column only, so that two
 * concurrent changes can never undo each other (a role change must not bring a
 * deactivated user back).
 */
public interface UserAdministration {

  record Account(Role role, boolean active) {
  }

  /** Empty for another tenant's user, as for an unknown one. */
  Optional<Account> find(TenantId tenantId, UserId userId);

  void setActive(TenantId tenantId, UserId userId, boolean active);

  void setRole(TenantId tenantId, UserId userId, Role role);
}
