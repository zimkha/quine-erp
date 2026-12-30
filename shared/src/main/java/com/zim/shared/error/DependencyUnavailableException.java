package com.zim.shared.error;

import java.util.Objects;

/**
 * A system the application depends on could not be reached or failed, so the
 * request was not carried out. Answers 503. The message is returned to the
 * client: it must not quote anything the dependency said.
 */
public class DependencyUnavailableException extends RuntimeException {

  private final String code;

  public DependencyUnavailableException(String code, String message) {
    super(message);
    this.code = Objects.requireNonNull(code, "Code cannot be null");
  }

  public String code() {
    return code;
  }
}
