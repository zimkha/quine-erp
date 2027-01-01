package com.zim.customer.domain.valueobject;

import com.zim.customer.domain.exception.InvalidValueException;

/** Messages never carry the value: it is personal data. */
final class TextRules {

  private TextRules() {
  }

  /**
   * Without surrounding spaces, unbreakable ones included; null when nothing
   * is left.
   */
  static String trimmed(String value) {
    if (value == null) {
      return null;
    }
    int start = 0;
    int end = value.length();
    while (start < end && isBlank(value.charAt(start))) {
      start++;
    }
    while (end > start && isBlank(value.charAt(end - 1))) {
      end--;
    }
    return start == end ? null : value.substring(start, end);
  }

  private static boolean isBlank(char character) {
    return Character.isWhitespace(character)
        || Character.isSpaceChar(character);
  }

  /** The trimmed text of an optional field, or null. */
  static String clean(
      String value, int max, boolean multiline, String code, String field
  ) {
    String text = trimmed(value);
    if (text == null) {
      return null;
    }
    if (text.length() > max || text.codePoints()
        .anyMatch(point -> isRefused(point, multiline))) {
      throw new InvalidValueException(code,
          field + " must be readable text of at most " + max + " characters");
    }
    return text;
  }

  private static boolean isRefused(int point, boolean multiline) {
    if (multiline && (point == '\n' || point == '\r' || point == '\t')) {
      return false;
    }
    // Half of a surrogate pair is not a character: the database would alter it.
    return Character.isISOControl(point)
        || (point >= Character.MIN_SURROGATE && point <= Character.MAX_SURROGATE)
        || (!multiline && (point == 0x2028 || point == 0x2029));
  }
}
