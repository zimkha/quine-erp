package com.zim.shared.store;

/**
 * The store cannot be used by the caller. Unknown, inactive or owned by
 * another tenant look exactly the same, so the message never echoes the id.
 * Not a {@code DomainException}: it answers 404, not 422.
 */
public class StoreNotFoundException extends RuntimeException {

  public static final String CODE = "STORE_NOT_FOUND";
  private static final String MESSAGE = "Store not found";

  public StoreNotFoundException() {
    super(MESSAGE);
  }

  public String code() {
    return CODE;
  }
}
