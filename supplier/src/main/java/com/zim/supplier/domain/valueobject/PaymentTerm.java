package com.zim.supplier.domain.valueobject;

import com.zim.shared.domain.InvalidValueException;

import java.math.BigDecimal;

/** The days a supplier gives to pay. Zero means cash. */
public record PaymentTerm(int days) {

  private static final int MAX_DAYS = 365;

  public PaymentTerm {
    if (days < 0 || days > MAX_DAYS) {
      throw invalid();
    }
  }

  /** Null when absent. A fraction is refused, never rounded. */
  public static PaymentTerm ofNullable(BigDecimal days) {
    if (days == null) {
      return null;
    }
    // Range first: a huge exponent is never expanded.
    if (days.signum() < 0
        || days.compareTo(BigDecimal.valueOf(MAX_DAYS)) > 0
        || days.stripTrailingZeros().scale() > 0) {
      throw invalid();
    }
    return new PaymentTerm(days.intValue());
  }

  private static InvalidValueException invalid() {
    return new InvalidValueException("INVALID_PAYMENT_TERM",
        "Payment term must be a whole number of days from 0 to 365");
  }
}
