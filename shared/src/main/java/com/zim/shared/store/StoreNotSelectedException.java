package com.zim.shared.store;

/**
 * A store-scoped request named no store, or not as a UUID. The message is
 * fixed: the submitted value is never echoed.
 */
public class StoreNotSelectedException extends RuntimeException {

  public static final String CODE = "STORE_NOT_SELECTED";
  private static final String MESSAGE =
      "A store must be selected with the " + RequestedStore.HEADER + " header";

  public StoreNotSelectedException() {
    super(MESSAGE);
  }

  public String code() {
    return CODE;
  }
}
