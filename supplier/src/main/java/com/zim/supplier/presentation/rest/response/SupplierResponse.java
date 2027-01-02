package com.zim.supplier.presentation.rest.response;

import com.zim.supplier.application.result.SupplierResult;

import java.time.Instant;
import java.util.UUID;

public record SupplierResponse(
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

  public static SupplierResponse from(SupplierResult supplier) {
    return new SupplierResponse(
        supplier.supplierId(), supplier.code(),
        supplier.name(), supplier.phone(), supplier.email(),
        supplier.address(), supplier.city(), supplier.country(),
        supplier.taxIdentifier(), supplier.paymentTermDays(),
        supplier.note(), supplier.status(), supplier.createdAt(),
        supplier.version());
  }
}
