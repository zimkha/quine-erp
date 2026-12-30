package com.zim.quine.security;

import com.zim.shared.web.ApiErrorResponse;
import com.zim.shared.web.GenericExceptionAdvice;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Instant;

/** Refusals of the filter chain, in the same body as every other error. */
final class SecurityErrorWriter {

  private static final Logger LOG =
      LoggerFactory.getLogger(SecurityErrorWriter.class);

  private final JsonMapper jsonMapper;

  SecurityErrorWriter(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  /** The reason a token was refused is never disclosed. */
  AuthenticationEntryPoint unauthenticated(String code, String message) {
    return (request, response, exception) -> {
      response.setHeader(
          HttpHeaders.WWW_AUTHENTICATE,
          GenericExceptionAdvice.WWW_AUTHENTICATE_VALUE);
      write(response, HttpStatus.UNAUTHORIZED, code, message);
    };
  }

  /**
   * A refused token is 401. Keys that cannot be fetched are not the caller's
   * fault: 503, and the request is still refused.
   */
  AuthenticationFailureHandler failure(AuthenticationEntryPoint entryPoint) {
    return (request, response, exception) -> {
      if (exception instanceof AuthenticationServiceException) {
        LOG.error("Could not verify a token: the identity provider is unavailable");
        write(
            response,
            HttpStatus.SERVICE_UNAVAILABLE,
            "IDENTITY_PROVIDER_UNAVAILABLE",
            "The identity provider is unavailable");
      } else {
        entryPoint.commence(request, response, exception);
      }
    };
  }

  AccessDeniedHandler accessDenied() {
    return (request, response, exception) -> write(
        response,
        HttpStatus.FORBIDDEN,
        "ACCESS_DENIED",
        "You are not allowed to do this");
  }

  private void write(
      HttpServletResponse response,
      HttpStatus status,
      String code,
      String message
  ) throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    jsonMapper.writeValue(
        response.getOutputStream(),
        new ApiErrorResponse(code, message, Instant.now()));
  }
}
