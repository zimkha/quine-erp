package com.zim.identity.domain.valueobject;

import java.util.Objects;

/**
 * The {@code sub} of the user's account at the identity provider: an opaque
 * string (OIDC Core, section 2), set at creation and never changed. It is the
 * only link between a token and a user; e-mails are never used for that.
 */
public record IdentitySubject(String value) {

  private static final int MAX_LENGTH = 255;

  public IdentitySubject {
    Objects.requireNonNull(value, "Identity subject cannot be null");
    if (value.isBlank() || value.length() > MAX_LENGTH) {
      throw new IllegalArgumentException(
          "Identity subject must have 1 to " + MAX_LENGTH + " characters");
    }
  }

  @Override
  public String toString() {
    return value;
  }
}
