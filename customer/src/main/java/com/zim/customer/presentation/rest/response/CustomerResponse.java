package com.zim.customer.presentation.rest.response;

import com.zim.customer.application.result.CustomerResult;

import java.time.Instant;
import java.util.UUID;

public record CustomerResponse(
    UUID customerId,
    String code,
    String type,
    String name,
    String phone,
    String email,
    String address,
    String city,
    String taxIdentifier,
    String note,
    String status,
    Instant createdAt,
    long version
) {

  /** Spring MVC writes responses to its debug logs. */
  @Override
  public String toString() {
    return "CustomerResponse[customerId=" + customerId + "]";
  }

  public static CustomerResponse from(CustomerResult customer) {
    return new CustomerResponse(
        customer.customerId(), customer.code(), customer.type(),
        customer.name(), customer.phone(), customer.email(),
        customer.address(), customer.city(), customer.taxIdentifier(),
        customer.note(), customer.status(), customer.createdAt(),
        customer.version());
  }
}
