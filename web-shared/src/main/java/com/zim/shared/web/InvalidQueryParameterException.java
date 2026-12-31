package com.zim.shared.web;

/**
 * A value a controller refuses itself, in the query or the body. The message
 * is fixed text: the submitted value is never echoed.
 */
public class InvalidQueryParameterException extends RuntimeException {

  public InvalidQueryParameterException(String message) {
    super(message);
  }
}
