package com.zim.supplier.domain.valueobject;

import com.zim.shared.value.TextRules;
import java.util.Objects;

public record TaxIdentifier(String value) {

  public TaxIdentifier {
    value = TextRules.clean(
        value, 50, false, "INVALID_TAX_IDENTIFIER", "Tax identifier");
    Objects.requireNonNull(value, "Tax identifier cannot be blank");
  }

  /** Null for an absent or blank value. */
  public static TaxIdentifier ofNullable(String value) {
    return TextRules.trimmed(value) == null ? null : new TaxIdentifier(value);
  }
}
