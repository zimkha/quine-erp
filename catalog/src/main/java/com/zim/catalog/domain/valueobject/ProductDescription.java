package com.zim.catalog.domain.valueobject;

import com.zim.catalog.domain.exception.InvalidValueException;

import java.util.Objects;

public record ProductDescription(String value) {

  public static final int MAX_LENGTH = 2000;

  public ProductDescription {
    Objects.requireNonNull(value, "Product description cannot be null");
    value = value.strip();
    if (value.isEmpty() || value.length() > MAX_LENGTH
        || value.chars().anyMatch(ProductDescription::isForbidden)
        || TextRules.hasUnpairedSurrogate(value)) {
      throw new InvalidValueException("INVALID_PRODUCT_DESCRIPTION",
          "Product description must be at most 2000 readable characters");
    }
  }

  /** A description is optional: absent or blank means none. */
  public static ProductDescription ofNullable(String value) {
    return value == null || value.isBlank() ? null : new ProductDescription(value);
  }

  private static boolean isForbidden(int character) {
    return Character.isISOControl(character)
        && character != '\n' && character != '\r' && character != '\t';
  }
}
