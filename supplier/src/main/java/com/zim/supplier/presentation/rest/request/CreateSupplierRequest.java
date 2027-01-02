package com.zim.supplier.presentation.rest.request;

import java.math.BigDecimal;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code paymentTermDays} has no constraint: a bad value is a 422. */
public record CreateSupplierRequest(
    @Size(max = 30) String code,
    @NotBlank @Size(max = 200) String name,
    @Size(max = 30) String phone,
    @Size(max = 254) String email,
    @Size(max = 250) String address,
    @Size(max = 100) String city,
    @Size(max = 100) String country,
    @Size(max = 50) String taxIdentifier,
    BigDecimal paymentTermDays,
    @Size(max = 1000) String note
) {

  /** Personal data must not reach a log through this record. */
  @Override
  public String toString() {
    return "CreateSupplierRequest";
  }
}
