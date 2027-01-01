package com.zim.customer.presentation.rest.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code type} stays text, so that an unknown value is a 422, not a 400. */
public record CreateCustomerRequest(
    @Size(max = 30) String code,
    String type,
    @NotBlank @Size(max = 200) String name,
    @Size(max = 30) String phone,
    @Size(max = 254) String email,
    @Size(max = 250) String address,
    @Size(max = 100) String city,
    @Size(max = 50) String taxIdentifier,
    @Size(max = 1000) String note
) {

  /** Personal data must not reach a log through this record. */
  @Override
  public String toString() {
    return "CreateCustomerRequest";
  }
}
