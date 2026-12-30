package com.zim.identity.domain.repository;

import com.zim.identity.domain.model.User;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.TenantId;

import java.util.Optional;

public interface UserRepository {

  /**
   * Inserts a new user. A race on the unique e-mail or on the single owner
   * is reported with the same {@code BusinessRuleViolationException} as the
   * checks made before saving.
   */
  void save(User user);

  boolean existsByEmail(Email email);

  /** False for a user of another tenant, as for an unknown one. */
  boolean existsById(TenantId tenantId, UserId userId);

  boolean existsOwnerByTenantId(TenantId tenantId);

  Optional<User> findByEmail(Email email);

  /**
   * Not tenant-scoped on purpose: the subject of a validated token is what
   * gives the tenant. A deactivated user is not found.
   */
  Optional<User> findBySubject(IdentitySubject subject);
}
