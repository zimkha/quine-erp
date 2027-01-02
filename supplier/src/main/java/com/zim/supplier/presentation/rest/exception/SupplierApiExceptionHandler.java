package com.zim.supplier.presentation.rest.exception;

import com.zim.supplier.application.exception.SupplierNotFoundException;
import com.zim.supplier.presentation.rest.SupplierController;
import com.zim.shared.web.AdviceOrder;
import com.zim.shared.web.ApiErrorResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import static com.zim.shared.web.GenericExceptionAdvice.error;

/** Only the exceptions the supplier module owns. */
@RestControllerAdvice(basePackageClasses = SupplierController.class)
@Order(AdviceOrder.MODULE)
public class SupplierApiExceptionHandler {

  @ExceptionHandler(SupplierNotFoundException.class)
  public ResponseEntity<ApiErrorResponse> handleSupplierNotFound(
      SupplierNotFoundException exception
  ) {
    return error(HttpStatus.NOT_FOUND, exception.code(), exception.getMessage());
  }
}
