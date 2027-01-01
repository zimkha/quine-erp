package com.zim.customer.presentation.rest.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Replaces the whole record: an optional field left out is cleared.
 * {@code type} stays text, so that an unknown value is a 422, not a 400.
 */
public record UpdateCustomerRequest(
    @NotNull String type,
    @NotBlank @Size(max = 200) String name,
    @Size(max = 30) String phone,
    @Size(max = 254) String email,
    @Size(max = 250) String address,
    @Size(max = 100) String city,
    @Size(max = 50) String taxIdentifier,
    @Size(max = 1000) String note,
    @NotNull Long version
) {

  /** Personal data must not reach a log through this record. */
  @Override
  public String toString() {
    return "UpdateCustomerRequest";
  }
}
