package com.zim.customer.domain.valueobject;

import com.zim.shared.value.TextRules;
import java.util.Objects;

public record City(String value) {

  public City {
    value = TextRules.clean(
        value, 100, false, "INVALID_CITY", "City");
    Objects.requireNonNull(value, "City cannot be blank");
  }

  /** Null for an absent or blank value. */
  public static City ofNullable(String value) {
    return TextRules.trimmed(value) == null ? null : new City(value);
  }
}
