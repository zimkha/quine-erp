package com.zim.shared.web;

/** Reads query parameters with fixed error texts, never echoing the value. */
public final class QueryParameters {

  private static final int MAX_QUERY = 200;

  private QueryParameters() {
  }

  public static int integer(String name, String value, int min, int max) {
    try {
      int number = Integer.parseInt(value);
      if (number >= min && number <= max) {
        return number;
      }
    } catch (NumberFormatException ignored) {
      // Same answer as out of range.
    }
    throw new InvalidQueryParameterException(
        name + ": must be between " + min + " and " + max);
  }

  /** The searched text, stripped; null when absent or blank: no filter. */
  public static String text(String value) {
    return text("q", value, MAX_QUERY);
  }

  /** Same rules for any free-text parameter. */
  public static String text(String name, String value, int max) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String text = value.strip();
    if (text.chars().anyMatch(Character::isISOControl)) {
      throw new InvalidQueryParameterException(name + ": must be readable text");
    }
    if (text.length() > max) {
      throw new InvalidQueryParameterException(
          name + ": must be at most " + max + " characters");
    }
    return text;
  }
}
