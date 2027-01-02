package com.zim.supplier.application.result;

import com.zim.supplier.domain.model.Supplier;
import com.zim.supplier.domain.model.SupplierDetails;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Function;

public record SupplierResult(
    UUID supplierId,
    String code,
    String name,
    String phone,
    String email,
    String address,
    String city,
    String country,
    String taxIdentifier,
    Integer paymentTermDays,
    String note,
    String status,
    Instant createdAt,
    long version
) {

  public static SupplierResult from(Supplier supplier) {
    SupplierDetails details = supplier.details();
    return new SupplierResult(
        supplier.id().value(),
        supplier.code().value(),
        details.name().value(),
        value(details.phone(), phone -> phone.value()),
        value(details.email(), email -> email.value()),
        value(details.address(), address -> address.value()),
        value(details.city(), city -> city.value()),
        value(details.country(), country -> country.value()),
        value(details.taxIdentifier(), tax -> tax.value()),
        value(details.paymentTerm(), term -> term.days()),
        value(details.note(), note -> note.value()),
        supplier.status().name(),
        supplier.createdAt(),
        supplier.version());
  }

  private static <T, R> R value(T field, Function<T, R> read) {
    return field == null ? null : read.apply(field);
  }
}
