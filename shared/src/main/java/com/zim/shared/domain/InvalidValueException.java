package com.zim.shared.domain;

/** A value object was given a value an aggregate does not allow. */
public final class InvalidValueException extends DomainException {

  public InvalidValueException(String code, String message) {
    super(code, message);
  }
}
