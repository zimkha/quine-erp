package com.zim.identity.infrastructure.keycloak;

import com.sun.net.httpserver.HttpServer;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.PlainPassword;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.error.DependencyUnavailableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Against a fake HTTP server; the real Keycloak is covered in bootstrap. */
class KeycloakIdentityProviderAccountsTest {

  private static final Email EMAIL = new Email("owner@example.com");
  private static final PlainPassword PASSWORD =
      new PlainPassword("not-a-real-password-1");

  private final List<String> requests = new CopyOnWriteArrayList<>();
  private HttpServer server;
  private int tokenStatus = 200;
  private int createStatus = 201;
  private long createDelayMillis;

  @BeforeEach
  void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", exchange -> {
      String path = exchange.getRequestURI().getPath();
      requests.add(exchange.getRequestMethod() + " " + path);
      exchange.getRequestBody().readAllBytes();
      byte[] body = new byte[0];
      int status;
      if (path.endsWith("/token")) {
        status = tokenStatus;
        body = "{\"access_token\":\"t\"}".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
      } else if ("POST".equals(exchange.getRequestMethod())) {
        sleep(createDelayMillis);
        status = createStatus;
        exchange.getResponseHeaders().add(
            "Location", "http://kc/admin/realms/quine/users/sub-42");
      } else {
        status = 204;
      }
      exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
      try (OutputStream out = exchange.getResponseBody()) {
        out.write(body);
      }
    });
    server.start();
  }

  @AfterEach
  void stop() {
    server.stop(0);
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.clearSynchronization();
    }
  }

  @Test
  void shouldReturnTheSubjectFromTheLocationHeader() {
    TransactionSynchronizationManager.initSynchronization();

    assertThat(accounts().create(EMAIL, PASSWORD))
        .isEqualTo(new IdentitySubject("sub-42"));
  }

  @ParameterizedTest
  @ValueSource(ints = {
      TransactionSynchronization.STATUS_ROLLED_BACK,
      TransactionSynchronization.STATUS_UNKNOWN
  })
  void shouldDeleteTheAccountWhenTheTransactionDoesNotCommit(int outcome) {
    TransactionSynchronizationManager.initSynchronization();
    accounts().create(EMAIL, PASSWORD);

    complete(outcome);

    assertThat(requests).contains("DELETE /admin/realms/quine/users/sub-42");
  }

  @Test
  void shouldKeepTheAccountWhenTheTransactionCommits() {
    TransactionSynchronizationManager.initSynchronization();
    accounts().create(EMAIL, PASSWORD);

    complete(TransactionSynchronization.STATUS_COMMITTED);

    assertThat(requests).noneMatch(request -> request.startsWith("DELETE"));
  }

  @Test
  void shouldCreateNothingOutsideATransaction() {
    assertThatThrownBy(() -> accounts().create(EMAIL, PASSWORD))
        .isInstanceOf(IllegalStateException.class);
    assertThat(requests).isEmpty();
  }

  @Test
  void shouldReportATakenEmailAndNeverDelete() {
    createStatus = 409;
    TransactionSynchronizationManager.initSynchronization();

    assertThatThrownBy(() -> accounts().create(EMAIL, PASSWORD))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code").isEqualTo("EMAIL_ALREADY_EXISTS");
    assertThat(TransactionSynchronizationManager.getSynchronizations())
        .isEmpty();
  }

  @ParameterizedTest
  @ValueSource(ints = {401, 403, 500, 503})
  void shouldReportTheProviderUnavailableOnAFailure(int status) {
    createStatus = status;
    TransactionSynchronizationManager.initSynchronization();

    assertUnavailable(accounts());
  }

  @Test
  void shouldReportTheProviderUnavailableWhenNoTokenIsGiven() {
    tokenStatus = 401;
    TransactionSynchronizationManager.initSynchronization();

    assertUnavailable(accounts());
  }

  @Test
  void shouldGiveUpOnASlowProvider() {
    createDelayMillis = 1_000;
    TransactionSynchronizationManager.initSynchronization();

    assertUnavailable(new KeycloakIdentityProviderAccounts(
        settings(), Duration.ofSeconds(1), Duration.ofMillis(200)));
  }

  @Test
  void shouldReportTheProviderUnavailableWhenItCannotBeReached() {
    server.stop(0);
    TransactionSynchronizationManager.initSynchronization();

    assertUnavailable(accounts());
  }

  @Test
  void shouldNeverPrintTheClientSecret() {
    assertThat(settings().toString()).doesNotContain("the-secret-value");
  }

  @Test
  void shouldRefuseABlankSecret() {
    assertThatThrownBy(() -> new KeycloakSettings("http://kc", "quine", "c", " "))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("QUINE_KEYCLOAK_PROVISIONER_SECRET");
  }

  private static void assertUnavailable(KeycloakIdentityProviderAccounts accounts) {
    assertThatThrownBy(() -> accounts.create(EMAIL, PASSWORD))
        .isInstanceOf(DependencyUnavailableException.class)
        .hasMessage("The identity provider is unavailable")
        .extracting("code").isEqualTo("IDENTITY_PROVIDER_UNAVAILABLE");
  }

  private static void complete(int status) {
    TransactionSynchronizationManager.getSynchronizations()
        .forEach(synchronization -> synchronization.afterCompletion(status));
  }

  private KeycloakIdentityProviderAccounts accounts() {
    return new KeycloakIdentityProviderAccounts(settings());
  }

  private KeycloakSettings settings() {
    return new KeycloakSettings(
        "http://127.0.0.1:" + server.getAddress().getPort(),
        "quine", "quine-provisioner", "the-secret-value-" + UUID.randomUUID());
  }

  private static void sleep(long millis) {
    try {
      Thread.sleep(millis);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
