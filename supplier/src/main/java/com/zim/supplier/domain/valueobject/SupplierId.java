package com.zim.supplier.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record SupplierId(UUID value) {

  public SupplierId {
    Objects.requireNonNull(value, "Supplier id cannot be null");
  }
}
