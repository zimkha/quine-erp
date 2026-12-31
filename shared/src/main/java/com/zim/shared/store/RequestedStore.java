package com.zim.shared.store;

import com.zim.shared.domain.StoreId;

import java.util.UUID;

/**
 * Reads the store a caller asks for. The result is a request, never an
 * authority: only a {@link CurrentStoreProvider} may use it, after checking it.
 */
public final class RequestedStore {

  public static final String HEADER = "X-Store-Id";

  private RequestedStore() {
  }

  /** Accepts the canonical 36-character UUID form only, in either case. */
  public static StoreId parse(String headerValue) {
    if (headerValue == null) {
      throw new StoreNotSelectedException();
    }
    String value = headerValue.trim();
    try {
      UUID uuid = UUID.fromString(value);
      // fromString also accepts short forms such as 1-1-1-1-1.
      if (!uuid.toString().equalsIgnoreCase(value)) {
        throw new StoreNotSelectedException();
      }
      return new StoreId(uuid);
    } catch (IllegalArgumentException e) {
      throw new StoreNotSelectedException();
    }
  }
}
