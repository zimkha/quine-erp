package com.zim.customer.domain.valueobject;

import com.zim.customer.domain.exception.InvalidValueException;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** The same rules as a user's e-mail: ASCII only, stored lower-cased. */
public record EmailAddress(String value) {

  private static final Pattern STRUCTURE = Pattern.compile(
      "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+$");

  public EmailAddress {
    Objects.requireNonNull(value, "E-mail cannot be null");
    // Checked before lower-casing, which turns some non-ASCII letters into
    // ASCII ones.
    if (value.length() > 254 || !STRUCTURE.matcher(value).matches()) {
      throw new InvalidValueException("INVALID_EMAIL",
          "E-mail must be a valid address of at most 254 characters");
    }
    value = value.toLowerCase(Locale.ROOT);
  }

  public static EmailAddress ofNullable(String raw) {
    String text = TextRules.trimmed(raw);
    return text == null ? null : new EmailAddress(text);
  }
}
