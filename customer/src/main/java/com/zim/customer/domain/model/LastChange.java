package com.zim.customer.domain.model;

import com.zim.shared.actor.ActorId;

import java.time.Instant;
import java.util.Objects;

/** Who last changed a customer, and when. */
public record LastChange(Instant at, ActorId by) {

  public LastChange {
    Objects.requireNonNull(at);
    Objects.requireNonNull(by);
  }
}
