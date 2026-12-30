package com.zim.identity.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record StoreMembershipId(UUID value) {

  public StoreMembershipId {
    Objects.requireNonNull(value, "Store membership id cannot be null");
  }

  @Override
  public String toString() {
    return value.toString();
  }
}
