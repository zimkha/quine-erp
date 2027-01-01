package com.zim.customer.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record CustomerId(UUID value) {

  public CustomerId {
    Objects.requireNonNull(value, "Customer id cannot be null");
  }
}
