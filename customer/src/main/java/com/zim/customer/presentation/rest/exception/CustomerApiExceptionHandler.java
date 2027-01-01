package com.zim.customer.presentation.rest.exception;

import com.zim.customer.application.exception.CustomerNotFoundException;
import com.zim.customer.presentation.rest.CustomerController;
import com.zim.shared.web.AdviceOrder;
import com.zim.shared.web.ApiErrorResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import static com.zim.shared.web.GenericExceptionAdvice.error;

/** Only the exceptions the customer module owns. */
@RestControllerAdvice(basePackageClasses = CustomerController.class)
@Order(AdviceOrder.MODULE)
public class CustomerApiExceptionHandler {

  @ExceptionHandler(CustomerNotFoundException.class)
  public ResponseEntity<ApiErrorResponse> handleCustomerNotFound(
      CustomerNotFoundException exception
  ) {
    return error(HttpStatus.NOT_FOUND, exception.code(), exception.getMessage());
  }
}
