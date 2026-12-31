package com.zim.identity.application.port;

import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.PlainPassword;

/**
 * The accounts held by the identity provider, which owns the passwords.
 */
public interface IdentityProviderAccounts {

  /**
   * Creates an account. It must be called inside a unit of work, and the
   * account is deleted again if that unit of work does not commit.
   *
   * <p>Fails with {@code EMAIL_ALREADY_EXISTS} if the provider already has the
   * e-mail, and with {@code DependencyUnavailableException} if the provider
   * cannot be used.
   */
  IdentitySubject create(Email email, PlainPassword password);

  /** Deletes an account; an unknown one is not an error. */
  void delete(IdentitySubject subject);
}
