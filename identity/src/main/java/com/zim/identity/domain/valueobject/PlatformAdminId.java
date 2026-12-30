package com.zim.identity.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record PlatformAdminId(UUID value) {

  public PlatformAdminId {
    Objects.requireNonNull(value, "Platform admin id cannot be null");
  }
}
