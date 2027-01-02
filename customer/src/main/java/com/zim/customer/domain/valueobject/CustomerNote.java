package com.zim.customer.domain.valueobject;

import com.zim.shared.value.TextRules;
import java.util.Objects;

public record CustomerNote(String value) {

  public CustomerNote {
    value = TextRules.clean(
        value, 1000, true, "INVALID_CUSTOMER_NOTE", "Note");
    Objects.requireNonNull(value, "Note cannot be blank");
  }

  /** Null for an absent or blank value. */
  public static CustomerNote ofNullable(String value) {
    return TextRules.trimmed(value) == null ? null : new CustomerNote(value);
  }
}
