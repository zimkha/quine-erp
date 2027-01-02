package com.zim.customer.domain.valueobject;

import com.zim.shared.value.TextRules;
import com.zim.shared.domain.InvalidValueException;

public record CustomerName(String value) {

  public CustomerName {
    value = TextRules.clean(
        value, 200, false, "INVALID_CUSTOMER_NAME", "Name");
    if (value == null) {
      throw new InvalidValueException(
          "INVALID_CUSTOMER_NAME", "Name is required");
    }
  }
}
