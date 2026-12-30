package com.zim.identity.domain.model;

import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.AggregateRoot;
import com.zim.shared.domain.TenantId;

import java.time.Instant;
import java.util.Objects;

/**
 * A person who can sign in, through an account at the identity provider. A user belongs to exactly one tenant (PO
 * decision 5), and the user created at registration is the tenant's owner.
 */
public final class User extends AggregateRoot {

  private final UserId id;
  private final TenantId tenantId;
  private final Email email;
  private final IdentitySubject subject;
  private final Role role;
  private final Instant createdAt;

  private User(
      UserId id,
      TenantId tenantId,
      Email email,
      IdentitySubject subject,
      Role role,
      Instant createdAt
  ) {
    this.id = Objects.requireNonNull(id, "User id cannot be null");
    this.tenantId = Objects.requireNonNull(tenantId, "Tenant id cannot be null");
    this.email = Objects.requireNonNull(email, "E-mail cannot be null");
    this.subject =
        Objects.requireNonNull(subject, "Identity subject cannot be null");
    this.role = Objects.requireNonNull(role, "Role cannot be null");
    this.createdAt =
        Objects.requireNonNull(createdAt, "Created at cannot be null");
  }

  public static User createOwner(
      UserId id,
      TenantId tenantId,
      Email email,
      IdentitySubject subject,
      Instant createdAt
  ) {
    return new User(id, tenantId, email, subject, Role.OWNER, createdAt);
  }

  /** A user added by the owner. There is only one owner, set at registration. */
  public static User createMember(
      UserId id,
      TenantId tenantId,
      Email email,
      IdentitySubject subject,
      Role role,
      Instant createdAt
  ) {
    if (role == Role.OWNER) {
      throw new IllegalArgumentException("A member cannot be an owner");
    }
    return new User(id, tenantId, email, subject, role, createdAt);
  }

  /** Rebuilds a stored user. No rule runs: it was valid when saved. */
  public static User restore(
      UserId id,
      TenantId tenantId,
      Email email,
      IdentitySubject subject,
      Role role,
      Instant createdAt
  ) {
    return new User(id, tenantId, email, subject, role, createdAt);
  }

  public UserId id() {
    return id;
  }

  public TenantId tenantId() {
    return tenantId;
  }

  public Email email() {
    return email;
  }

  public IdentitySubject subject() {
    return subject;
  }

  public Role role() {
    return role;
  }

  public boolean isOwner() {
    return role == Role.OWNER;
  }

  public Instant createdAt() {
    return createdAt;
  }
}
