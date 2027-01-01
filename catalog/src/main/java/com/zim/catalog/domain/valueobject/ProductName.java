package com.zim.catalog.domain.valueobject;

import com.zim.catalog.domain.exception.InvalidValueException;

import java.util.Objects;

public record ProductName(String value) {

  public static final int MAX_LENGTH = 200;

  public ProductName {
    Objects.requireNonNull(value, "Product name cannot be null");
    value = value.strip();
    if (value.isEmpty() || value.length() > MAX_LENGTH
        || value.chars().anyMatch(Character::isISOControl)
        || TextRules.hasUnpairedSurrogate(value)) {
      throw new InvalidValueException("INVALID_PRODUCT_NAME",
          "Product name must be 1 to 200 readable characters");
    }
  }
}
