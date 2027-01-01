package com.zim.shared.web;

import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.DomainException;
import com.zim.shared.error.DependencyUnavailableException;
import com.zim.shared.store.StoreNotFoundException;
import com.zim.shared.store.StoreNotSelectedException;
import com.zim.shared.tenant.PlatformAdminNotResolvedException;
import com.zim.shared.tenant.TenantNotResolvedException;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.time.Instant;
import java.util.stream.Collectors;

/**
 * The exception mapping shared by every module: unscoped, and ordered last
 * so that a module advice, which handles only the exceptions its module
 * owns, is tried first. Each exception type is handled by exactly one
 * advice. Wire it with {@link WebSharedConfiguration}.
 */
@RestControllerAdvice
@Order(AdviceOrder.GENERIC)
public class GenericExceptionAdvice {

  /** Value of the {@code WWW-Authenticate} header of every 401. */
  public static final String WWW_AUTHENTICATE_VALUE =
      "Bearer realm=\"quine-erp\"";

  /**
   * Each part is {@code "<field>: <text>"} with a fixed English text from
   * {@link FieldErrorMessages}, never the validator's localized message.
   * Parts are sorted in plain {@code String} order because the raw field
   * error order varies between identical requests.
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiErrorResponse> handleInvalidRequest(
      MethodArgumentNotValidException exception
  ) {
    String message = exception.getBindingResult()
        .getFieldErrors()
        .stream()
        .map(error -> error.getField() + ": " + FieldErrorMessages.text(error))
        .distinct()
        .sorted()
        .collect(Collectors.joining("; "));

    return error(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
  }

  /**
   * A path variable could not be converted (e.g. a malformed organization
   * id). Only the parameter name is reported; the submitted value is never
   * echoed.
   */
  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ApiErrorResponse> handleArgumentTypeMismatch(
      MethodArgumentTypeMismatchException exception
  ) {
    return error(
        HttpStatus.BAD_REQUEST,
        "VALIDATION_FAILED",
        exception.getName() + ": must be a valid UUID"
    );
  }

  @ExceptionHandler(InvalidQueryParameterException.class)
  public ResponseEntity<ApiErrorResponse> handleInvalidQueryParameter(
      InvalidQueryParameterException exception
  ) {
    return error(
        HttpStatus.BAD_REQUEST,
        "VALIDATION_FAILED",
        exception.getMessage()
    );
  }

  /**
   * The body is missing, is not valid JSON or holds a value of the wrong
   * type. The parser's message is not returned, since it quotes the input.
   */
  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ApiErrorResponse> handleUnreadableMessage(
      HttpMessageNotReadableException exception
  ) {
    return error(
        HttpStatus.BAD_REQUEST,
        "VALIDATION_FAILED",
        "Request body is missing or malformed"
    );
  }

  /**
   * An upload over the configured size. Thrown before a handler is chosen, so
   * no module advice can see it; the only uploads are imports.
   */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<ApiErrorResponse> handleUploadTooLarge(
      MaxUploadSizeExceededException exception
  ) {
    return error(
        HttpStatus.CONTENT_TOO_LARGE,
        "IMPORT_FILE_TOO_LARGE",
        "The uploaded file is too large"
    );
  }

  @ExceptionHandler(MultipartException.class)
  public ResponseEntity<ApiErrorResponse> handleInvalidUpload(
      MultipartException exception
  ) {
    return error(
        HttpStatus.BAD_REQUEST,
        "VALIDATION_FAILED",
        "A non-empty multipart 'file' part is required"
    );
  }

  /**
   * The tenant of the request could not be established: fail closed with
   * 401. The body carries only the stable code and a generic message.
   */
  @ExceptionHandler(PlatformAdminNotResolvedException.class)
  public ResponseEntity<ApiErrorResponse> handlePlatformAdminNotResolved(
      PlatformAdminNotResolvedException exception
  ) {
    return error(
        HttpStatus.UNAUTHORIZED,
        PlatformAdminNotResolvedException.CODE,
        exception.getMessage()
    );
  }

  @ExceptionHandler(TenantNotResolvedException.class)
  public ResponseEntity<ApiErrorResponse> handleTenantNotResolved(
      TenantNotResolvedException exception
  ) {
    ResponseEntity<ApiErrorResponse> response = error(
        HttpStatus.UNAUTHORIZED,
        exception.code(),
        exception.getMessage()
    );
    return ResponseEntity
        .status(response.getStatusCode())
        .headers(response.getHeaders())
        .header(HttpHeaders.WWW_AUTHENTICATE, WWW_AUTHENTICATE_VALUE)
        .body(response.getBody());
  }

  /** A system we depend on is down: nothing was done, retry later. */
  @ExceptionHandler(DependencyUnavailableException.class)
  public ResponseEntity<ApiErrorResponse> handleDependencyUnavailable(
      DependencyUnavailableException exception
  ) {
    return error(
        HttpStatus.SERVICE_UNAVAILABLE,
        exception.code(),
        exception.getMessage()
    );
  }

  /** A store-scoped request that names no usable store. */
  @ExceptionHandler(StoreNotSelectedException.class)
  public ResponseEntity<ApiErrorResponse> handleStoreNotSelected(
      StoreNotSelectedException exception
  ) {
    return error(
        HttpStatus.BAD_REQUEST,
        exception.code(),
        exception.getMessage()
    );
  }

  /**
   * The store is unknown, inactive, another tenant's or not the caller's:
   * one answer for all, so none of them is revealed.
   */
  @ExceptionHandler(StoreNotFoundException.class)
  public ResponseEntity<ApiErrorResponse> handleStoreNotFound(
      StoreNotFoundException exception
  ) {
    return error(
        HttpStatus.NOT_FOUND,
        exception.code(),
        exception.getMessage()
    );
  }

  /**
   * A business rule rejected the command given the aggregate's current
   * state (e.g. adding a store to a closed organization).
   */
  @ExceptionHandler(BusinessRuleViolationException.class)
  public ResponseEntity<ApiErrorResponse> handleBusinessRuleViolation(
      BusinessRuleViolationException exception
  ) {
    return error(
        HttpStatus.CONFLICT,
        exception.code(),
        exception.getMessage()
    );
  }

  /**
   * Any other domain error: the request is well-formed but carries a value
   * the domain does not accept (e.g. an unsupported currency).
   */
  @ExceptionHandler(DomainException.class)
  public ResponseEntity<ApiErrorResponse> handleDomainException(
      DomainException exception
  ) {
    return error(
        HttpStatus.UNPROCESSABLE_CONTENT,
        exception.code(),
        exception.getMessage()
    );
  }

  @ExceptionHandler(OptimisticLockingFailureException.class)
  public ResponseEntity<ApiErrorResponse> handleConcurrentModification(
      OptimisticLockingFailureException exception
  ) {
    return error(
        HttpStatus.CONFLICT,
        "CONCURRENT_MODIFICATION",
        "The resource was modified by another request; "
            + "reload it and retry"
    );
  }

  /**
   * A database constraint rejected the write. The message is kept generic
   * so that SQL details are not leaked to clients.
   */
  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ApiErrorResponse> handleDataIntegrityViolation(
      DataIntegrityViolationException exception
  ) {
    return error(
        HttpStatus.CONFLICT,
        "DATA_INTEGRITY_VIOLATION",
        "The request conflicts with existing data"
    );
  }

  /**
   * Builds an error response in the shared {@link ApiErrorResponse} shape.
   * Public so that module advices, which live in their own packages, build
   * their responses the same way.
   */
  public static ResponseEntity<ApiErrorResponse> error(
      HttpStatus status,
      String code,
      String message
  ) {
    return ResponseEntity
        .status(status)
        .body(new ApiErrorResponse(code, message, Instant.now()));
  }
}
