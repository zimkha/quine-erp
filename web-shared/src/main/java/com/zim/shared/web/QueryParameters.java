package com.zim.shared.web;

/** Reads query parameters with fixed error texts, never echoing the value. */
public final class QueryParameters {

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
}
