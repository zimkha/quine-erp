package com.zim.supplier.domain.valueobject;

import com.zim.shared.value.TextRules;
import java.util.Objects;

public record Address(String value) {

  public Address {
    value = TextRules.clean(
        value, 250, false, "INVALID_ADDRESS", "Address");
    Objects.requireNonNull(value, "Address cannot be blank");
  }

  /** Null for an absent or blank value. */
  public static Address ofNullable(String value) {
    return TextRules.trimmed(value) == null ? null : new Address(value);
  }
}
