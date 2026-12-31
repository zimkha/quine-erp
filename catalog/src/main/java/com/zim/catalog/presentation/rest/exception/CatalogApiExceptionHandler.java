package com.zim.catalog.presentation.rest.exception;

import com.zim.catalog.application.exception.ProductNotFoundException;
import com.zim.catalog.presentation.rest.ProductController;
import com.zim.shared.web.AdviceOrder;
import com.zim.shared.web.ApiErrorResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import static com.zim.shared.web.GenericExceptionAdvice.error;

/** Only the exceptions the catalog owns. */
@RestControllerAdvice(basePackageClasses = ProductController.class)
@Order(AdviceOrder.MODULE)
public class CatalogApiExceptionHandler {

  @ExceptionHandler(ProductNotFoundException.class)
  public ResponseEntity<ApiErrorResponse> handleProductNotFound(
      ProductNotFoundException exception
  ) {
    return error(HttpStatus.NOT_FOUND, exception.code(), exception.getMessage());
  }
}
