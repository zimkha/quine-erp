package com.zim.identity.application.port;

import com.zim.shared.domain.StoreId;

import java.util.Objects;

public record StoreSnapshot(
    StoreId id,
    String code,
    String name,
    boolean active
) {

  public StoreSnapshot {
    Objects.requireNonNull(id, "Store id cannot be null");
    Objects.requireNonNull(code, "Store code cannot be null");
    Objects.requireNonNull(name, "Store name cannot be null");
  }
}
