package com.zim.shared.actor;

import java.util.Objects;
import java.util.UUID;

/** The user who performs an action, recorded by the module that keeps it. */
public record ActorId(UUID value) {

  public ActorId {
    Objects.requireNonNull(value, "Actor id cannot be null");
  }
}
