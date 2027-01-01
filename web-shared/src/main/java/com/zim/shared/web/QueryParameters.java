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
    String text = value == null ? "" : trim(value);
    if (text.isEmpty()) {
      return null;
    }
    if (text.chars().anyMatch(Character::isISOControl)) {
      throw new InvalidQueryParameterException(name + ": must be readable text");
    }
    if (text.length() > max) {
      throw new InvalidQueryParameterException(
          name + ": must be at most " + max + " characters");
    }
    return text;
  }

  /** Unbreakable spaces too: a pasted value often ends with one. */
  private static String trim(String value) {
    int start = 0;
    int end = value.length();
    while (start < end && isSpace(value.charAt(start))) {
      start++;
    }
    while (end > start && isSpace(value.charAt(end - 1))) {
      end--;
    }
    return value.substring(start, end);
  }

  private static boolean isSpace(char character) {
    return Character.isWhitespace(character)
        || Character.isSpaceChar(character);
  }
}
