package com.zim.identity.presentation.rest.exception;

import com.zim.identity.application.exception.UserNotFoundException;
import com.zim.identity.presentation.rest.UserController;
import com.zim.shared.web.AdviceOrder;
import com.zim.shared.web.ApiErrorResponse;
import com.zim.shared.web.GenericExceptionAdvice;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackageClasses = UserController.class)
@Order(AdviceOrder.MODULE)
public class IdentityApiExceptionHandler {

  @ExceptionHandler(UserNotFoundException.class)
  public ResponseEntity<ApiErrorResponse> handleUserNotFound(
      UserNotFoundException exception
  ) {
    return GenericExceptionAdvice.error(
        HttpStatus.NOT_FOUND, "USER_NOT_FOUND", exception.getMessage());
  }
}
