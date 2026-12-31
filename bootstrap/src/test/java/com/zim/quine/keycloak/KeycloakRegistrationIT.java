package com.zim.quine.keycloak;

import com.zim.organization.application.command.RegisterOrganizationCommand;
import com.zim.organization.application.handler.RegisterOrganizationHandler;
import com.zim.organization.application.result.RegisterOrganizationResult;
import com.zim.quine.PostgresContainerSupport;
import com.zim.quine.QuineApplication;
import com.zim.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Registration against a real Keycloak running the dev realm file. */
@SpringBootTest(classes = QuineApplication.class)
class KeycloakRegistrationIT {

  private static final String PASSWORD = "not-a-real-password-1";
  private static final String SECRET = UUID.randomUUID().toString();

  static final GenericContainer<?> KEYCLOAK =
      new GenericContainer<>("quay.io/keycloak/keycloak:26.8.4")
          .withCommand("start-dev", "--import-realm")
          .withEnv("KC_BOOTSTRAP_ADMIN_USERNAME", "it-admin")
          .withEnv("KC_BOOTSTRAP_ADMIN_PASSWORD", UUID.randomUUID().toString())
          .withEnv("QUINE_KEYCLOAK_PROVISIONER_SECRET", SECRET)
          .withCopyFileToContainer(
              MountableFile.forHostPath(
                  "../docker/keycloak/quine-realm.dev.json"),
              "/opt/keycloak/data/import/quine-realm.json")
          .withExposedPorts(8080)
          .waitingFor(Wait.forHttp("/realms/quine")
              .forPort(8080)
              .withStartupTimeout(Duration.ofMinutes(5)));

  static {
    KEYCLOAK.start();
  }

  @DynamicPropertySource
  static void configure(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", PostgresContainerSupport.POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", PostgresContainerSupport.POSTGRES::getUsername);
    registry.add("spring.datasource.password", PostgresContainerSupport.POSTGRES::getPassword);
    registry.add("quine.security.keycloak.url", KeycloakRegistrationIT::baseUrl);
    registry.add("quine.security.keycloak.client-secret", () -> SECRET);
  }

  @Autowired
  RegisterOrganizationHandler register;

  @Autowired
  JdbcTemplate jdbcTemplate;

  private final HttpClient http = HttpClient.newHttpClient();
  private final JsonMapper json = JsonMapper.builder().build();

  @Test
  void shouldGiveTheOwnerAnAccountThatCanObtainAToken() throws Exception {
    String email = uniqueEmail();

    RegisterOrganizationResult result = register.handle(command(email));

    String subject = jdbcTemplate.queryForObject(
        "SELECT identity_subject FROM identity.users WHERE tenant_id = ?",
        String.class, result.tenantId());
    HttpResponse<String> response = passwordGrant(email);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    String token = json.readTree(response.body()).get("access_token").asString();
    JsonNode claims = json.readTree(
        Base64.getUrlDecoder().decode(token.split("\\.")[1]));
    assertThat(claims.get("sub").asString()).isEqualTo(subject);
    assertThat(claims.get("iss").asString())
        .isEqualTo(baseUrl() + "/realms/quine");
    assertThat(claims.get("aud").toString()).contains("quine-api");
    assertThat(account(email).get(0).get("attributes").get("quine_managed")
        .get(0).asString()).isEqualTo("true");
  }

  /** A legal character in an e-mail must not be refused as a username. */
  @Test
  void shouldAcceptAnEmailWithAnApostrophe() throws Exception {
    String email = "o'brien-" + UUID.randomUUID() + "@example.com";

    register.handle(command(email));

    assertThat(account(email).size()).isEqualTo(1);
  }

  @Test
  void shouldDeleteTheAccountWhenTheRegistrationRollsBack() throws Exception {
    String email = uniqueEmail();
    jdbcTemplate.execute(
        "ALTER TABLE identity.store_memberships "
            + "ADD CONSTRAINT ck_test_refuse CHECK (false) NOT VALID");
    try {
      assertThatThrownBy(() -> register.handle(command(email)))
          .hasMessageContaining("ck_test_refuse");
    } finally {
      jdbcTemplate.execute(
          "ALTER TABLE identity.store_memberships DROP CONSTRAINT ck_test_refuse");
    }

    assertThat(account(email).size()).isZero();
  }

  @Test
  void shouldRefuseAnEmailKeycloakAlreadyHasAndKeepThatAccount()
      throws Exception {
    String email = uniqueEmail();
    register.handle(command(email));
    // An orphan: the account exists but the platform no longer knows it.
    jdbcTemplate.update(
        "DELETE FROM identity.store_memberships WHERE user_id = "
            + "(SELECT id FROM identity.users WHERE email = ?)", email);
    jdbcTemplate.update("DELETE FROM identity.users WHERE email = ?", email);

    assertThatThrownBy(() -> register.handle(command(email)))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code").isEqualTo("EMAIL_ALREADY_EXISTS");
    assertThat(account(email).size()).isEqualTo(1);
  }

  private HttpResponse<String> passwordGrant(String email) throws Exception {
    return post("/realms/quine/protocol/openid-connect/token", Map.of(
        "grant_type", "password", "client_id", "quine-dev-cli",
        "username", email, "password", PASSWORD));
  }

  private JsonNode account(String email) throws Exception {
    String token = json.readTree(post(
        "/realms/quine/protocol/openid-connect/token", Map.of(
            "grant_type", "client_credentials",
            "client_id", "quine-provisioner",
            "client_secret", SECRET)).body()).get("access_token").asString();
    HttpResponse<String> response = http.send(
        HttpRequest.newBuilder(URI.create(baseUrl()
                + "/admin/realms/quine/users?exact=true&briefRepresentation=false&email="
                + URLEncoder.encode(email, StandardCharsets.UTF_8)))
            .header("Authorization", "Bearer " + token)
            .build(),
        HttpResponse.BodyHandlers.ofString());
    assertThat(response.statusCode()).isEqualTo(200);
    return json.readTree(response.body());
  }

  private HttpResponse<String> post(String path, Map<String, String> form)
      throws IOException, InterruptedException {
    String body = form.entrySet().stream()
        .map(entry -> entry.getKey() + "="
            + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
        .collect(Collectors.joining("&"));
    return http.send(
        HttpRequest.newBuilder(URI.create(baseUrl() + path))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  private static String baseUrl() {
    return "http://" + KEYCLOAK.getHost() + ":" + KEYCLOAK.getMappedPort(8080);
  }

  private static RegisterOrganizationCommand command(String email) {
    return new RegisterOrganizationCommand(
        "Quincaillerie", "Quincaillerie " + UUID.randomUUID(), "XOF",
        "THIES-01", "Magasin principal", email, PASSWORD);
  }

  private static String uniqueEmail() {
    return "owner-" + UUID.randomUUID() + "@example.com";
  }
}
