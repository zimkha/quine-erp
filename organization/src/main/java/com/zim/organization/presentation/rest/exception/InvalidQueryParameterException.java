package com.zim.organization.presentation.rest.exception;

/** The message is fixed text: the submitted value is never echoed. */
public class InvalidQueryParameterException extends RuntimeException {

  public InvalidQueryParameterException(String message) {
    super(message);
  }
}
