package com.zim.supplier.domain.valueobject;

import com.zim.shared.value.TextRules;
import java.util.Objects;

public record SupplierNote(String value) {

  public SupplierNote {
    value = TextRules.clean(
        value, 1000, true, "INVALID_SUPPLIER_NOTE", "Note");
    Objects.requireNonNull(value, "Note cannot be blank");
  }

  /** Null for an absent or blank value. */
  public static SupplierNote ofNullable(String value) {
    return TextRules.trimmed(value) == null ? null : new SupplierNote(value);
  }
}
