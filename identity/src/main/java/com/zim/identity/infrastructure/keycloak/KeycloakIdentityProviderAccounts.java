package com.zim.identity.infrastructure.keycloak;

import com.zim.identity.application.port.IdentityProviderAccounts;
import com.zim.identity.domain.exception.InvalidValueException;
import com.zim.identity.domain.rule.EmailMustBeUniqueRule;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.PlainPassword;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.error.DependencyUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Keycloak admin REST API. Failures are logged by status only, and the cause
 * is not chained: a response body or a request could quote personal data.
 */
public final class KeycloakIdentityProviderAccounts
    implements IdentityProviderAccounts {

  static final String UNAVAILABLE_CODE = "IDENTITY_PROVIDER_UNAVAILABLE";

  private static final Logger LOG =
      LoggerFactory.getLogger(KeycloakIdentityProviderAccounts.class);

  // The HTTP calls of a registration hold a database connection.
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);

  private final KeycloakSettings settings;
  private final RestClient http;

  public KeycloakIdentityProviderAccounts(KeycloakSettings settings) {
    this(settings, CONNECT_TIMEOUT, READ_TIMEOUT);
  }

  KeycloakIdentityProviderAccounts(
      KeycloakSettings settings,
      Duration connectTimeout,
      Duration readTimeout
  ) {
    this.settings = Objects.requireNonNull(settings);
    JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
        HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(connectTimeout)
            .build()
    );
    factory.setReadTimeout(readTimeout);
    this.http = RestClient.builder()
        .baseUrl(settings.url())
        .requestFactory(factory)
        .build();
  }

  @Override
  public IdentitySubject create(Email email, PlainPassword password) {
    Objects.requireNonNull(email, "E-mail cannot be null");
    Objects.requireNonNull(password, "Password cannot be null");
    // Checked before creating: without it the account could not be undone.
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      throw new IllegalStateException(
          "An account can only be created inside a transaction");
    }

    IdentitySubject subject = createAccount(email, password);
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCompletion(int status) {
            if (status != STATUS_COMMITTED) {
              compensate(subject);
            }
          }
        }
    );
    return subject;
  }

  @Override
  public void delete(IdentitySubject subject) {
    Objects.requireNonNull(subject, "Identity subject cannot be null");
    String token = accessToken();
    try {
      http.delete()
          .uri("/admin/realms/{realm}/users/{id}",
              settings.realm(), subject.value())
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
          .retrieve()
          .toBodilessEntity();
    } catch (HttpClientErrorException.NotFound alreadyGone) {
      // Nothing to delete.
    } catch (RestClientException exception) {
      throw unavailable("delete an account", exception);
    }
  }

  private void compensate(IdentitySubject subject) {
    try {
      delete(subject);
    } catch (RuntimeException exception) {
      // The registration already failed; the orphan blocks its e-mail until
      // it is reconciled.
      LOG.error("Orphan identity account to delete: {}", subject);
    }
  }

  private IdentitySubject createAccount(Email email, PlainPassword password) {
    String token = accessToken();
    Map<String, Object> account = Map.of(
        "username", email.value(),
        "email", email.value(),
        "enabled", true,
        "attributes", Map.of("quine_managed", List.of("true")),
        "credentials", List.of(Map.of(
            "type", "password",
            "value", password.reveal(),
            "temporary", false
        ))
    );

    ResponseEntity<Void> response;
    try {
      response = http.post()
          .uri("/admin/realms/{realm}/users", settings.realm())
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(account)
          .retrieve()
          .toBodilessEntity();
    } catch (HttpClientErrorException.Conflict taken) {
      // Never delete here: it may be a concurrent registration's account.
      throw new BusinessRuleViolationException(
          new EmailMustBeUniqueRule(email, true));
    } catch (HttpClientErrorException.BadRequest refused) {
      LOG.warn("The identity provider refused an account (400)");
      throw new InvalidValueException(
          "INVALID_OWNER_ACCOUNT",
          "The identity provider refused the e-mail or the password");
    } catch (RestClientException exception) {
      throw unavailable("create an account", exception);
    }

    URI location = response.getHeaders().getLocation();
    if (location == null) {
      LOG.error("The identity provider created an account without a Location");
      throw unavailableException();
    }
    String path = location.getPath();
    return new IdentitySubject(path.substring(path.lastIndexOf('/') + 1));
  }

  private String accessToken() {
    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("grant_type", "client_credentials");
    form.add("client_id", settings.clientId());
    form.add("client_secret", settings.clientSecret());
    try {
      Map<?, ?> body = http.post()
          .uri("/realms/{realm}/protocol/openid-connect/token", settings.realm())
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .body(form)
          .retrieve()
          .body(Map.class);
      if (body != null && body.get("access_token") instanceof String token) {
        return token;
      }
      LOG.error("The identity provider returned no access token");
      throw unavailableException();
    } catch (RestClientException exception) {
      throw unavailable("get an access token", exception);
    }
  }

  private static DependencyUnavailableException unavailable(
      String action,
      RestClientException exception
  ) {
    LOG.error("Could not {}: {}", action,
        exception instanceof RestClientResponseException response
            ? "status " + response.getStatusCode().value()
            : exception.getClass().getSimpleName());
    return unavailableException();
  }

  private static DependencyUnavailableException unavailableException() {
    return new DependencyUnavailableException(
        UNAVAILABLE_CODE, "The identity provider is unavailable");
  }
}
