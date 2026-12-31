package com.zim.catalog.domain.valueobject;

final class TextRules {

  private TextRules() {
  }

  /**
   * Half of a surrogate pair is not a character: the database would store
   * {@code ?} and give back something else than what was accepted.
   */
  static boolean hasUnpairedSurrogate(String value) {
    return value.codePoints().anyMatch(point ->
        point >= Character.MIN_SURROGATE && point <= Character.MAX_SURROGATE);
  }
}
