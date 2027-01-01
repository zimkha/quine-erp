package com.zim.customer.domain.valueobject;

import com.zim.customer.domain.exception.InvalidValueException;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * An international number, stored and compared as {@code +} and digits. The
 * country code is required. Whether an operator serves it is not checked.
 */
public record PhoneNumber(String value) {

  private static final Pattern NORMALIZED =
      Pattern.compile("^\\+[1-9][0-9]{7,14}$");
  private static final Pattern DIGITS = Pattern.compile("^\\+?[0-9]+$");

  public PhoneNumber {
    Objects.requireNonNull(value, "Phone number cannot be null");
    String compact = withoutSpacesDotsDashes(value);
    // "+33 (0)6..." would otherwise become a valid but different number.
    boolean trunkZero = compact.contains("(0)");
    compact = internationalPrefix(compact.replace("(", "").replace(")", ""));
    if (trunkZero || !NORMALIZED.matcher(compact).matches()) {
      throw new InvalidValueException("INVALID_PHONE",
          "Phone must be an international number with its country code");
    }
    value = compact;
  }

  public static PhoneNumber ofNullable(String raw) {
    String text = TextRules.trimmed(raw);
    return text == null ? null : new PhoneNumber(text);
  }

  /**
   * What a searched text looks for in stored numbers, if it looks like a
   * number: a national leading zero is ignored.
   */
  public static Optional<String> searchDigits(String query) {
    String compact = withoutSpacesDotsDashes(query)
        .replace("(", "").replace(")", "");
    if (!DIGITS.matcher(compact).matches()) {
      return Optional.empty();
    }
    if (compact.startsWith("00")) {
      compact = internationalPrefix(compact);
    } else if (compact.startsWith("0")) {
      compact = compact.substring(1);
    }
    // "+" alone would be found in every number.
    return compact.chars().anyMatch(Character::isDigit)
        ? Optional.of(compact) : Optional.empty();
  }

  private static String internationalPrefix(String compact) {
    return compact.startsWith("00") ? "+" + compact.substring(2) : compact;
  }

  private static String withoutSpacesDotsDashes(String value) {
    return value.codePoints()
        .filter(point -> !Character.isSpaceChar(point)
            && point != '.' && point != '-')
        .collect(StringBuilder::new, StringBuilder::appendCodePoint,
            StringBuilder::append)
        .toString();
  }
}
