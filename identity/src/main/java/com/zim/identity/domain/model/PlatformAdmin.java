package com.zim.identity.domain.model;

import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.PlatformAdminId;

import java.time.Instant;
import java.util.Objects;

/**
 * An operator of the platform: no tenant. Being one is a fact of this
 * database, never a claim of a token.
 */
public record PlatformAdmin(
    PlatformAdminId id,
    IdentitySubject subject,
    Email email,
    boolean active,
    Instant createdAt
) {

  public PlatformAdmin {
    Objects.requireNonNull(id);
    Objects.requireNonNull(subject);
    Objects.requireNonNull(email);
    Objects.requireNonNull(createdAt);
  }
}
