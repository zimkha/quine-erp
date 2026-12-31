package com.zim.catalog.application.exception;

/**
 * Unknown, or another tenant's: the same answer, with a fixed message so
 * the two cannot be told apart.
 */
public class ProductNotFoundException extends RuntimeException {

  public ProductNotFoundException() {
    super("Product not found");
  }

  public String code() {
    return "PRODUCT_NOT_FOUND";
  }
}
