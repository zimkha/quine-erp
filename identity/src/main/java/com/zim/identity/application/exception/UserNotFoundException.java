package com.zim.identity.application.exception;

/**
 * No such user in the caller's tenant. A user of another tenant is reported
 * the same way. No endpoint raises it yet, so no advice maps it.
 */
public class UserNotFoundException extends RuntimeException {

  public static final String CODE = "USER_NOT_FOUND";
  private static final String MESSAGE = "User not found";

  public UserNotFoundException() {
    super(MESSAGE);
  }

  public String code() {
    return CODE;
  }
}
