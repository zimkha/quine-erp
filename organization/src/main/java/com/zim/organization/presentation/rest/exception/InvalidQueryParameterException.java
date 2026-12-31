package com.zim.organization.presentation.rest.exception;

/**
 * A value the controller refuses itself, in the query or the body. The message
 * is fixed text: the submitted value is never echoed.
 */
public class InvalidQueryParameterException extends RuntimeException {

  public InvalidQueryParameterException(String message) {
    super(message);
  }
}
