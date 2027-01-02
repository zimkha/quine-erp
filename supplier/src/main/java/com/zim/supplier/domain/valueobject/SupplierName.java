package com.zim.supplier.domain.valueobject;

import com.zim.shared.value.TextRules;
import com.zim.shared.domain.InvalidValueException;

public record SupplierName(String value) {

  public SupplierName {
    value = TextRules.clean(
        value, 200, false, "INVALID_SUPPLIER_NAME", "Name");
    if (value == null) {
      throw new InvalidValueException(
          "INVALID_SUPPLIER_NAME", "Name is required");
    }
  }
}
