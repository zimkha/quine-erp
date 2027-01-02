package com.zim.supplier.application.exception;

/**
 * Unknown, or another tenant's: the same answer, with a fixed message so
 * the two cannot be told apart.
 */
public class SupplierNotFoundException extends RuntimeException {

  public SupplierNotFoundException() {
    super("Supplier not found");
  }

  public String code() {
    return "SUPPLIER_NOT_FOUND";
  }
}
