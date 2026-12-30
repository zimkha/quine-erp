package com.zim.identity.domain.valueobject;

import com.zim.identity.domain.exception.InvalidValueException;

/** What a user may do inside their tenant. Stored here, never read from a token. */
public enum Role {
  /** Everything, including users and closing the organization. */
  OWNER,
  /** Manages stores. */
  MANAGER,
  /** Sees the stores they are attached to. */
  STAFF;

  /** The role an owner may give to another user: any but OWNER. */
  public static Role parseAssignable(String value) {
    for (Role role : values()) {
      if (role != OWNER && role.name().equals(value)) {
        return role;
      }
    }
    throw new InvalidValueException("INVALID_ROLE", "Role must be MANAGER or STAFF");
  }
}
