package com.zim.customer.application.exception;

/**
 * Unknown, or another tenant's: the same answer, with a fixed message so
 * the two cannot be told apart.
 */
public class CustomerNotFoundException extends RuntimeException {

  public CustomerNotFoundException() {
    super("Customer not found");
  }

  public String code() {
    return "CUSTOMER_NOT_FOUND";
  }
}
