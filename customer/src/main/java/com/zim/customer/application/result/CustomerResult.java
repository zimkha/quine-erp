package com.zim.customer.application.result;

import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.model.CustomerDetails;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Function;

public record CustomerResult(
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

  public static CustomerResult from(Customer customer) {
    CustomerDetails details = customer.details();
    return new CustomerResult(
        customer.id().value(),
        customer.code().value(),
        details.type().name(),
        details.name().value(),
        value(details.phone(), phone -> phone.value()),
        value(details.email(), email -> email.value()),
        value(details.address(), address -> address.value()),
        value(details.city(), city -> city.value()),
        value(details.taxIdentifier(), tax -> tax.value()),
        value(details.note(), note -> note.value()),
        customer.status().name(),
        customer.createdAt(),
        customer.version());
  }

  private static <T> String value(T field, Function<T, String> read) {
    return field == null ? null : read.apply(field);
  }
}
