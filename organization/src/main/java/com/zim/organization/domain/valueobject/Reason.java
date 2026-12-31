package com.zim.organization.domain.valueobject;

import java.util.Objects;

/**
 * Why the platform suspended or rejected. Free text that may hold personal or
 * commercial data: {@code toString} hides it so it never reaches a log.
 */
public record Reason(String value) {

  public static final int MAX_LENGTH = 500;

  public Reason {
    Objects.requireNonNull(value, "Reason cannot be null");
    value = value.strip();
    if (value.isEmpty() || value.length() > MAX_LENGTH
        || value.chars().anyMatch(Reason::isForbidden)) {
      throw new IllegalArgumentException("Invalid reason");
    }
  }

  /** Line breaks and tabs are text; other controls cannot be stored. */
  private static boolean isForbidden(int character) {
    return Character.isISOControl(character)
        && "\n\r\t".indexOf(character) < 0;
  }

  @Override
  public String toString() {
    return "Reason[hidden]";
  }
}
