package com.zim.supplier.domain.valueobject;

import com.zim.shared.value.TextRules;

import java.util.Objects;

/** Free text: there is no country list yet. */
public record Country(String value) {

  public Country {
    value = TextRules.clean(
        value, 100, false, "INVALID_COUNTRY", "Country");
    Objects.requireNonNull(value, "Country cannot be blank");
  }

  /** Null for an absent or blank value. */
  public static Country ofNullable(String value) {
    return TextRules.trimmed(value) == null ? null : new Country(value);
  }
}
