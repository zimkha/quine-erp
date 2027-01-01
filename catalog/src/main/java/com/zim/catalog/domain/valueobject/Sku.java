package com.zim.catalog.domain.valueobject;

import com.zim.catalog.domain.exception.InvalidValueException;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** The reference of a product, unique within its tenant and never changed. */
public record Sku(String value) {

  public static final int MAX_LENGTH = 80;

  private static final Pattern FORMAT =
      Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._/-]{0,79}$");

  public Sku {
    Objects.requireNonNull(value, "SKU cannot be null");
    value = value.strip();
    // Checked before upper-casing: upper-casing turns some non-ASCII letters
    // into ASCII ones, which would then be accepted.
    if (!FORMAT.matcher(value).matches()) {
      throw new InvalidValueException("INVALID_SKU",
          "SKU must be 1 to 80 letters, digits, '.', '_', '/' or '-', "
              + "starting with a letter or a digit");
    }
    value = value.toUpperCase(Locale.ROOT);
  }
}
