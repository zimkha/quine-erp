package com.zim.customer.domain.exception;

import com.zim.shared.domain.DomainException;

/** A value object was given a value a customer does not allow. */
public final class InvalidValueException extends DomainException {

  public InvalidValueException(String code, String message) {
    super(code, message);
  }
}
