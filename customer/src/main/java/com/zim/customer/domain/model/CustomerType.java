package com.zim.customer.domain.model;

import com.zim.customer.domain.exception.InvalidValueException;

import java.util.Arrays;

public enum CustomerType {
  INDIVIDUAL,
  COMPANY;

  /** An individual when absent. */
  public static CustomerType parse(String value) {
    if (value == null) {
      return INDIVIDUAL;
    }
    return Arrays.stream(values())
        .filter(type -> type.name().equals(value))
        .findFirst()
        .orElseThrow(() -> new InvalidValueException(
            "INVALID_CUSTOMER_TYPE", "Type must be INDIVIDUAL or COMPANY"));
  }
}
