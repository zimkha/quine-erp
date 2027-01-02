package com.zim.quine.keycloak;

import com.zim.quine.PostgresContainerSupport;
import com.zim.quine.QuineApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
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
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The whole authentication and authorization path over real HTTP, with a real
 * Keycloak running the two dev realms. Nothing is faked.
 */
@SpringBootTest(
    classes = QuineApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthenticationEndToEndIT {

  private static final String PASSWORD = "not-a-real-password-1";
  private static final String PROVISIONER_SECRET = UUID.randomUUID().toString();
  private static final String ADMIN_PASSWORD = UUID.randomUUID().toString();

  static final GenericContainer<?> KEYCLOAK =
      new GenericContainer<>("quay.io/keycloak/keycloak:26.8.4")
          .withCommand("start-dev", "--import-realm")
          .withEnv("KC_BOOTSTRAP_ADMIN_USERNAME", "it-admin")
          .withEnv("KC_BOOTSTRAP_ADMIN_PASSWORD", UUID.randomUUID().toString())
          .withEnv("QUINE_KEYCLOAK_PROVISIONER_SECRET", PROVISIONER_SECRET)
          .withEnv("QUINE_PLATFORM_ADMIN_PASSWORD", ADMIN_PASSWORD)
          .withCopyFileToContainer(
              MountableFile.forHostPath("../docker/keycloak/quine-realm.dev.json"),
              "/opt/keycloak/data/import/quine-realm.json")
          .withCopyFileToContainer(
              MountableFile.forHostPath(
                  "../docker/keycloak/quine-platform-realm.dev.json"),
              "/opt/keycloak/data/import/quine-platform-realm.json")
          .withExposedPorts(8080)
          .waitingFor(Wait.forHttp("/realms/quine-platform")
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
    registry.add("quine.security.keycloak.url", AuthenticationEndToEndIT::keycloak);
    registry.add("quine.security.keycloak.client-secret", () -> PROVISIONER_SECRET);
    registry.add("quine.security.oidc.issuer-uri", () -> realm("quine"));
    registry.add("quine.security.oidc.jwk-set-uri",
        () -> realm("quine") + "/protocol/openid-connect/certs");
    registry.add("quine.security.platform-oidc.issuer-uri",
        () -> realm("quine-platform"));
    registry.add("quine.security.platform-oidc.jwk-set-uri",
        () -> realm("quine-platform") + "/protocol/openid-connect/certs");
    registry.add("quine.platform.bootstrap.subject",
        () -> "00000000-0000-4000-8000-000000000001");
    registry.add("quine.platform.bootstrap.email", () -> "admin@quine.local");
  }

  @LocalServerPort
  int port;

  @Autowired
  JdbcTemplate jdbcTemplate;

  @Autowired
  RequestMappingHandlerMapping requestMappingHandlerMapping;

  private final HttpClient http = HttpClient.newHttpClient();
  private final JsonMapper json = JsonMapper.builder().build();

  @Test
  void shouldAuthenticateAndAuthorizeFromRegistrationToClosure()
      throws Exception {
    // --- registration is the only public route
    String emailA = email("owner-a");
    String emailB = email("owner-b");
    JsonNode orgA = register(emailA);
    JsonNode orgB = register(emailB);
    String a = orgA.get("organizationId").asString();
    String hqA = orgA.get("headquartersId").asString();
    String hqB = orgB.get("headquartersId").asString();
    String ownerA = token("quine", "quine-dev-cli", emailA, PASSWORD);
    String ownerB = token("quine", "quine-dev-cli", emailB, PASSWORD);

    assertThat(ok(200, get("/api/me", ownerA)).get("role").asString())
        .isEqualTo("OWNER");
    assertThat(storeIds(ownerA)).containsExactly(hqA);

    // --- nobody activates their own organization
    String newStore = "{\"storeCode\":\"S-2\",\"storeName\":\"Second\"}";
    refused(409, "ORGANIZATION_PENDING_VALIDATION",
        post("/api/organizations/" + a + "/stores", ownerA, newStore));
    refused(409, "ORGANIZATION_PENDING_VALIDATION",
        post("/api/users", ownerA, user(email("early"), "STAFF", hqA)));
    refused(409, "ORGANIZATION_PENDING_VALIDATION",
        post("/api/customers", ownerA, "{\"name\":\"Early\"}"));
    refused(409, "ORGANIZATION_PENDING_VALIDATION",
        get("/api/customers", ownerA));
    refused(409, "ORGANIZATION_PENDING_VALIDATION",
        post("/api/suppliers", ownerA, "{\"name\":\"Early\"}"));
    refused(409, "ORGANIZATION_PENDING_VALIDATION",
        get("/api/suppliers", ownerA));
    assertThat(post("/api/organizations/" + a + "/activation", ownerA, "")
        .statusCode()).isEqualTo(404);

    // --- the platform administrator does, with a token of another realm
    String admin = token("quine-platform", "quine-platform-dev-cli",
        "admin@quine.local", ADMIN_PASSWORD);
    refused(401, "AUTHENTICATION_REQUIRED",
        get("/api/platform/organizations", ownerA));
    refused(401, "AUTHENTICATION_REQUIRED",
        get("/api/platform/organizations", null));
    refused(401, "TENANT_NOT_RESOLVED", get("/api/me", admin));
    refused(400, "VALIDATION_FAILED",
        get("/api/platform/organizations?size=0", admin));

    JsonNode pending = ok(200, get(
        "/api/platform/organizations?status=PENDING_ACTIVATION&size=100", admin));
    assertThat(pending.get("items").valueStream()
        .map(item -> item.get("organizationId").asString())).contains(a);
    ok(200, post("/api/platform/organizations/" + a + "/activation", admin, ""));
    refused(409, "ORGANIZATION_ALREADY_ACTIVE",
        post("/api/platform/organizations/" + a + "/activation", admin, ""));
    refused(404, "ORGANIZATION_NOT_FOUND", post(
        "/api/platform/organizations/" + UUID.randomUUID() + "/activation",
        admin, ""));

    // --- the owner builds the team
    String second = ok(201, post(
        "/api/organizations/" + a + "/stores", ownerA, newStore))
        .get("storeId").asString();
    String ownerId = ok(200, get("/api/me", ownerA)).get("userId").asString();
    ok(201, post("/api/users/" + ownerId + "/stores", ownerA,
        "{\"storeId\":\"" + second + "\"}"));
    assertThat(storeIds(ownerA)).containsExactlyInAnyOrder(hqA, second);

    String managerEmail = email("manager");
    String staffEmail = email("staff");
    ok(201, post("/api/users", ownerA, user(managerEmail, "MANAGER", hqA)));
    String staffId = ok(201, post(
        "/api/users", ownerA, user(staffEmail, "STAFF", second)))
        .get("userId").asString();
    refused(422, "INVALID_ROLE",
        post("/api/users", ownerA, user(email("x"), "OWNER", hqA)));
    refused(404, "STORE_NOT_FOUND",
        post("/api/users", ownerA, user(email("y"), "STAFF", hqB)));
    refused(409, "EMAIL_ALREADY_EXISTS",
        post("/api/users", ownerA, user(staffEmail, "STAFF", hqA)));

    // --- what each role may do
    String manager = token("quine", "quine-dev-cli", managerEmail, PASSWORD);
    String staff = token("quine", "quine-dev-cli", staffEmail, PASSWORD);
    String third = "{\"storeCode\":\"S-3\",\"storeName\":\"Third\"}";
    ok(201, post("/api/organizations/" + a + "/stores", manager, third));
    refused(403, "ACCESS_DENIED",
        post("/api/organizations/" + a + "/closure", manager, ""));
    refused(403, "ACCESS_DENIED",
        post("/api/users", manager, user(email("z"), "STAFF", hqA)));

    // --- customers: the owner and the manager, never the staff
    jdbcTemplate.update("DELETE FROM identity.store_memberships WHERE user_id = "
        + "(SELECT id FROM identity.users WHERE email = ?)", managerEmail);
    assertThat(storeIds(manager)).isEmpty();
    String newCustomer = "{\"name\":\"Awa\",\"phone\":\"+221 77 000 11 22\"}";
    var customer = ok(201, post("/api/customers", manager, newCustomer));
    assertThat(customer.get("code").asString()).isEqualTo("CLI-000001");
    String customerPath =
        "/api/customers/" + customer.get("customerId").asString();
    ok(200, get(customerPath, ownerA));
    // Tenant-scoped: a store header, even another tenant's, changes nothing.
    assertThat(ok(200, http.send(HttpRequest
        .newBuilder(URI.create("http://localhost:" + port + "/api/customers"))
        .header("Authorization", "Bearer " + ownerA)
        .header("X-Store-Id", hqB)
        .build(), HttpResponse.BodyHandlers.ofString()))
        .get("totalElements").asInt()).isEqualTo(1);
    // With the real wiring, a failed insert gives its number back: the
    // counter is written in the creation's transaction.
    jdbcTemplate.execute("ALTER TABLE customer.customers "
        + "ADD CONSTRAINT test_refuse CHECK (name <> 'boom') NOT VALID");
    assertThat(post("/api/customers", ownerA, "{\"name\":\"boom\"}")
        .statusCode()).isGreaterThanOrEqualTo(400);
    jdbcTemplate.execute(
        "ALTER TABLE customer.customers DROP CONSTRAINT test_refuse");
    assertThat(jdbcTemplate.queryForObject(
        "SELECT last_number FROM customer.customer_code_counters "
            + "WHERE tenant_id = (SELECT tenant_id FROM customer.customers "
            + "WHERE id = ?::uuid)",
        Long.class, customer.get("customerId").asString())).isEqualTo(1);
    refused(404, "CUSTOMER_NOT_FOUND", get(customerPath, ownerB));
    refused(409, "CUSTOMER_PHONE_ALREADY_EXISTS",
        post("/api/customers", ownerA, newCustomer));
    refused(403, "ACCESS_DENIED", get("/api/customers", staff));
    refused(403, "ACCESS_DENIED", get(customerPath, staff));
    refused(403, "ACCESS_DENIED",
        post("/api/customers", staff, newCustomer));
    refused(401, "TENANT_NOT_RESOLVED", get("/api/customers", null));
    refused(401, "TENANT_NOT_RESOLVED", get("/api/customers", admin));
    assertThat(jdbcTemplate.queryForObject(
        "SELECT u.email FROM customer.customers c "
            + "JOIN identity.users u ON u.id = c.created_by "
            + "WHERE c.id = ?::uuid",
        String.class, customer.get("customerId").asString()))
        .isEqualTo(managerEmail);

    // Change, deactivate and reactivate, by the manager and the owner.
    String change = "{\"type\":\"COMPANY\",\"name\":\"Awa SARL\",\"version\":0}";
    refused(403, "ACCESS_DENIED", put(customerPath, staff, change));
    refused(403, "ACCESS_DENIED",
        post(customerPath + "/deactivation", staff, ""));
    refused(403, "ACCESS_DENIED",
        post(customerPath + "/reactivation", staff, ""));
    refused(404, "CUSTOMER_NOT_FOUND", put(customerPath, ownerB, change));
    refused(404, "CUSTOMER_NOT_FOUND",
        post(customerPath + "/deactivation", ownerB, ""));
    refused(404, "CUSTOMER_NOT_FOUND",
        post(customerPath + "/reactivation", ownerB, ""));
    refused(401, "TENANT_NOT_RESOLVED", put(customerPath, admin, change));
    assertThat(ok(200, put(customerPath, manager, change))
        .get("version").asInt()).isEqualTo(1);
    refused(409, "CONCURRENT_MODIFICATION",
        put(customerPath, ownerA, change));
    ok(200, post(customerPath + "/deactivation", manager, ""));
    refused(409, "CUSTOMER_ALREADY_INACTIVE",
        post(customerPath + "/deactivation", ownerA, ""));
    assertThat(ok(200, post(customerPath + "/reactivation", ownerA, ""))
        .get("version").asInt()).isEqualTo(3);
    assertThat(jdbcTemplate.queryForObject(
        "SELECT u.email FROM customer.customers c "
            + "JOIN identity.users u ON u.id = c.updated_by "
            + "WHERE c.id = ?::uuid",
        String.class, customer.get("customerId").asString()))
        .isEqualTo(emailA);

    // --- suppliers: same rules, and a phone a customer has is free here
    var supplier = ok(201, post("/api/suppliers", manager, newCustomer));
    assertThat(supplier.get("code").asString()).isEqualTo("FOU-000001");
    String supplierPath =
        "/api/suppliers/" + supplier.get("supplierId").asString();
    ok(200, get(supplierPath, ownerA));
    assertThat(ok(200, get("/api/suppliers", ownerA))
        .get("totalElements").asInt()).isEqualTo(1);
    // Ownership is checked first: B is still pending here.
    refused(404, "SUPPLIER_NOT_FOUND", get(supplierPath, ownerB));
    refused(409, "SUPPLIER_PHONE_ALREADY_EXISTS",
        post("/api/suppliers", ownerA, newCustomer));
    refused(403, "ACCESS_DENIED", get("/api/suppliers", staff));
    refused(403, "ACCESS_DENIED", get(supplierPath, staff));
    refused(403, "ACCESS_DENIED",
        post("/api/suppliers", staff, newCustomer));
    refused(401, "TENANT_NOT_RESOLVED", get("/api/suppliers", null));
    refused(401, "TENANT_NOT_RESOLVED", get("/api/suppliers", admin));
    assertThat(jdbcTemplate.queryForObject(
        "SELECT u.email FROM supplier.suppliers s "
            + "JOIN identity.users u ON u.id = s.created_by "
            + "WHERE s.id = ?::uuid",
        String.class, supplier.get("supplierId").asString()))
        .isEqualTo(managerEmail);

    assertThat(storeIds(staff)).containsExactly(second);
    ok(200, get("/api/organization", manager));
    refused(403, "ACCESS_DENIED", get("/api/organization", staff));

    // --- the owner, and only the owner, lists the accounts of their tenant
    var accounts = ok(200, get("/api/users", ownerA)).get("items")
        .valueStream().toList();
    assertThat(accounts)
        .extracting(user -> user.get("email").asString())
        .containsExactly(emailA, managerEmail, staffEmail);
    assertThat(accounts)
        .extracting(user -> user.get("role").asString())
        .containsExactly("OWNER", "MANAGER", "STAFF");
    assertThat(accounts.get(2).get("storeIds").valueStream()
        .map(store -> store.asString())).containsExactly(second);
    assertThat(get("/api/users", ownerB).body())
        .doesNotContain(managerEmail, staffEmail);
    refused(403, "ACCESS_DENIED", get("/api/users", manager));
    refused(403, "ACCESS_DENIED", get("/api/users", staff));
    // The role is checked before the parameters.
    refused(403, "ACCESS_DENIED", get("/api/users?role=x", manager));
    // Another tenant's store looks like an unknown one.
    assertThat(ok(200, get("/api/users?storeId=" + second, ownerB))
        .get("items").valueStream()).isEmpty();
    assertThat(ok(200, get("/api/users?storeId=" + second + "&role=STAFF",
        ownerA)).get("totalElements").asInt()).isEqualTo(1);
    refused(401, "TENANT_NOT_RESOLVED", get("/api/users", null));
    refused(403, "ACCESS_DENIED",
        post("/api/organizations/" + a + "/stores", staff, third));
    refused(403, "ACCESS_DENIED", post("/api/users/" + staffId + "/stores",
        staff, "{\"storeId\":\"" + hqA + "\"}"));

    // --- the owner changes a role and deactivates an account, effective at once
    String staffAccount = "/api/users/" + staffId;
    refused(403, "ACCESS_DENIED",
        post(staffAccount + "/deactivation", manager, ""));
    refused(404, "USER_NOT_FOUND",
        post(staffAccount + "/deactivation", ownerB, ""));
    refused(404, "USER_NOT_FOUND",
        put(staffAccount + "/role", ownerB, "{\"role\":\"MANAGER\"}"));
    ok(200, put(staffAccount + "/role", ownerA, "{\"role\":\"MANAGER\"}"));
    ok(200, get("/api/organization", staff));
    refused(409, "USER_ALREADY_HAS_ROLE",
        put(staffAccount + "/role", ownerA, "{\"role\":\"MANAGER\"}"));
    ok(200, put(staffAccount + "/role", ownerA, "{\"role\":\"STAFF\"}"));
    refused(403, "ACCESS_DENIED", get("/api/organization", staff));
    refused(422, "INVALID_ROLE",
        put(staffAccount + "/role", ownerA, "{\"role\":\"OWNER\"}"));
    refused(409, "OWNER_CANNOT_BE_DEACTIVATED",
        post("/api/users/" + ownerId + "/deactivation", ownerA, ""));
    refused(409, "OWNER_ROLE_CANNOT_BE_CHANGED",
        put("/api/users/" + ownerId + "/role", ownerA,
            "{\"role\":\"STAFF\"}"));

    ok(200, post(staffAccount + "/deactivation", ownerA, ""));
    refused(401, "TENANT_NOT_RESOLVED", get("/api/me", staff));
    refused(409, "USER_ALREADY_INACTIVE",
        post(staffAccount + "/deactivation", ownerA, ""));
    // A role change does not bring a deactivated user back.
    ok(200, put(staffAccount + "/role", ownerA, "{\"role\":\"MANAGER\"}"));
    refused(401, "TENANT_NOT_RESOLVED", get("/api/me", staff));
    ok(200, put(staffAccount + "/role", ownerA, "{\"role\":\"STAFF\"}"));
    assertThat(get("/api/users", ownerA).body()).contains("\"active\":false");
    refused(409, "USER_INACTIVE", post(
        "/api/users/" + staffId + "/stores", ownerA,
        "{\"storeId\":\"" + hqA + "\"}"));
    ok(200, post(staffAccount + "/reactivation", ownerA, ""));
    assertThat(storeIds(staff)).containsExactly(second);

    // --- another tenant sees nothing
    refused(404, "ORGANIZATION_NOT_FOUND",
        post("/api/organizations/" + a + "/closure", ownerB, ""));
    refused(404, "USER_NOT_FOUND", post("/api/users/" + staffId + "/stores",
        ownerB, "{\"storeId\":\"" + hqB + "\"}"));

    // --- the database decides, at once, whatever the token still says
    jdbcTemplate.update("UPDATE identity.users SET role = 'STAFF' "
        + "WHERE email = ?", managerEmail);
    refused(403, "ACCESS_DENIED",
        post("/api/organizations/" + a + "/stores", manager, third));
    jdbcTemplate.update("DELETE FROM identity.store_memberships "
        + "WHERE user_id = ?::uuid", staffId);
    assertThat(storeIds(staff)).isEmpty();
    jdbcTemplate.update("DELETE FROM identity.users WHERE id = ?::uuid", staffId);
    refused(401, "TENANT_NOT_RESOLVED", get("/api/me", staff));

    // --- the tenant reads its own organization, whatever its status
    var own = get("/api/organization", ownerA);
    ok(200, own);
    assertThat(own.body()).contains(a, "\"status\":\"ACTIVE\"").doesNotContain("tenantId");
    refused(401, "TENANT_NOT_RESOLVED", get("/api/organization", null));

    // --- suspension, reinstatement and their trace
    String platform = "/api/platform/organizations/" + a;
    refused(400, "VALIDATION_FAILED",
        post(platform + "/suspension", admin, "{\"reason\":\"  \"}"));
    refused(401, "AUTHENTICATION_REQUIRED",
        post(platform + "/suspension", ownerA, "{\"reason\":\"x\"}"));
    // A decision that cannot be traced does not happen.
    jdbcTemplate.execute("ALTER TABLE organization.platform_audit_log "
        + "ADD CONSTRAINT test_no_trace CHECK (false) NOT VALID");
    assertThat(post(platform + "/suspension", admin, "{\"reason\":\"x\"}")
        .statusCode()).isGreaterThanOrEqualTo(400);
    jdbcTemplate.execute("ALTER TABLE organization.platform_audit_log "
        + "DROP CONSTRAINT test_no_trace");
    assertThat(get("/api/organization", ownerA).body())
        .contains("\"status\":\"ACTIVE\"");
    ok(200, post(platform + "/suspension", admin, "{\"reason\":\"unpaid\"}"));
    refused(409, "ORGANIZATION_ALREADY_SUSPENDED",
        post(platform + "/suspension", admin, "{\"reason\":\"again\"}"));
    refused(409, "ORGANIZATION_SUSPENDED",
        post("/api/users", ownerA, user(email("suspended"), "STAFF", hqA)));
    assertThat(get("/api/organization", ownerA).body()).contains("\"SUSPENDED\"");
    refused(409, "ORGANIZATION_SUSPENDED", get("/api/customers", ownerA));
    refused(409, "ORGANIZATION_SUSPENDED", get("/api/suppliers", ownerA));
    refused(409, "ORGANIZATION_SUSPENDED",
        post("/api/suppliers", ownerA, "{\"name\":\"Late\"}"));
    String supplierId = jdbcTemplate.queryForObject(
        "SELECT s.id::text FROM supplier.suppliers s "
            + "JOIN identity.users u ON u.tenant_id = s.tenant_id "
            + "WHERE u.email = ?", String.class, emailA);
    refused(409, "ORGANIZATION_SUSPENDED",
        get("/api/suppliers/" + supplierId, ownerA));
    refused(409, "ORGANIZATION_SUSPENDED",
        post("/api/customers", ownerA, "{\"name\":\"Late\"}"));
    String customerId = jdbcTemplate.queryForObject(
        "SELECT c.id::text FROM customer.customers c "
            + "JOIN identity.users u ON u.id = c.created_by WHERE u.email = ?",
        String.class, managerEmail);
    refused(409, "ORGANIZATION_SUSPENDED",
        get("/api/customers/" + customerId, ownerA));
    refused(409, "ORGANIZATION_SUSPENDED", put(
        "/api/customers/" + customerId, ownerA,
        "{\"type\":\"COMPANY\",\"name\":\"Late\",\"version\":3}"));
    refused(409, "ORGANIZATION_SUSPENDED", post(
        "/api/customers/" + customerId + "/deactivation", ownerA, ""));
    refused(409, "ORGANIZATION_SUSPENDED", post(
        "/api/customers/" + customerId + "/reactivation", ownerA, ""));
    // The accounts stay readable whatever the status.
    ok(200, get("/api/users", ownerA));
    refused(409, "ORGANIZATION_CANNOT_BE_REJECTED",
        post(platform + "/rejection", admin, "{\"reason\":\"x\"}"));
    ok(200, post(platform + "/reinstatement", admin, ""));
    assertThat(ok(200, get("/api/suppliers", ownerA))
        .get("totalElements").asInt()).isEqualTo(1);
    assertThat(ok(200, get("/api/customers", ownerA))
        .get("totalElements").asInt()).isEqualTo(1);
    refused(409, "ORGANIZATION_ALREADY_ACTIVE",
        post(platform + "/reinstatement", admin, ""));
    assertThat(jdbcTemplate.queryForList(
        "SELECT action FROM organization.platform_audit_log "
            + "WHERE organization_id = ?::uuid ORDER BY occurred_at",
        String.class, a))
        .containsExactly("ACTIVATED", "SUSPENDED", "REINSTATED");
    assertThatThrownBy(() -> jdbcTemplate.update(
        "DELETE FROM organization.platform_audit_log"))
        .hasMessageContaining("append only");

    // --- the platform reads one organization and acts on its stores
    var detail = get(platform, admin);
    ok(200, detail);
    assertThat(detail.body()).contains("ownerEmail", "createdAt", second)
        .doesNotContain("tenantId");
    refused(404, "ORGANIZATION_NOT_FOUND",
        get("/api/platform/organizations/" + UUID.randomUUID(), admin));
    refused(401, "AUTHENTICATION_REQUIRED", get(platform, ownerA));
    String secondStore = platform + "/stores/" + second;
    ok(200, post(secondStore + "/deactivation", admin, ""));
    refused(409, "STORE_ALREADY_INACTIVE",
        post(secondStore + "/deactivation", admin, ""));
    // An inactive store still filters the accounts attached to it.
    assertThat(ok(200, get("/api/users?storeId=" + second, ownerA))
        .get("items").valueStream()
        .map(user -> user.get("email").asString())).containsExactly(emailA);
    ok(200, post(secondStore + "/reactivation", admin, ""));
    refused(409, "STORE_ALREADY_ACTIVE",
        post(secondStore + "/reactivation", admin, ""));
    refused(409, "STORE_DOES_NOT_BELONG_TO_ORGANIZATION",
        post(platform + "/stores/" + hqB + "/deactivation", admin, ""));
    assertThat(jdbcTemplate.queryForObject(
        "SELECT count(*) FROM organization.platform_audit_log "
            + "WHERE store_id = ?::uuid", Integer.class, second))
        .isEqualTo(2);

    // --- search and counts
    var found = ok(200, get(
        "/api/platform/organizations?q=QUINCAILLERIE&size=100", admin));
    assertThat(found.get("totalElements").asInt()).isGreaterThanOrEqualTo(2);
    assertThat(found.get("countsByStatus").get("ACTIVE").asInt())
        .isGreaterThanOrEqualTo(1);
    // A wildcard typed by the caller is an ordinary character.
    assertThat(ok(200, get("/api/platform/organizations?q=%25", admin))
        .get("totalElements").asInt()).isZero();
    refused(400, "VALIDATION_FAILED", get(
        "/api/platform/organizations?q=" + "a".repeat(161), admin));

    // --- a rejected registration stays rejected and frees its legal name
    String legalName = "Refused " + UUID.randomUUID();
    String rejectedEmail = email("r1");
    var first = post(
        "/api/organizations", null, registration(legalName, rejectedEmail));
    ok(201, first);
    String refusedId = json.readTree(first.body()).get("organizationId").asString();
    var queue = get(
        "/api/platform/organizations?status=PENDING_ACTIVATION&size=100", admin);
    assertThat(queue.body()).contains("ownerEmail", "r1-").doesNotContain("tenantId");
    String rejection = "/api/platform/organizations/" + refusedId + "/rejection";
    ok(200, post(rejection, admin, "{\"reason\":\"incomplete file\"}"));
    refused(409, "ORGANIZATION_ALREADY_REJECTED",
        post(rejection, admin, "{\"reason\":\"again\"}"));
    refused(409, "ORGANIZATION_CANNOT_BE_ACTIVATED", post(
        "/api/platform/organizations/" + refusedId + "/activation", admin, ""));
    refused(409, "ORGANIZATION_REJECTED", get("/api/customers",
        token("quine", "quine-dev-cli", rejectedEmail, PASSWORD)));
    refused(409, "ORGANIZATION_REJECTED", get("/api/suppliers",
        token("quine", "quine-dev-cli", rejectedEmail, PASSWORD)));
    ok(201, post("/api/organizations", null, registration(legalName, email("r2"))));

    // --- a platform account is only an admin while our row says so
    jdbcTemplate.update("UPDATE identity.platform_admins SET active = false");
    refused(401, "AUTHENTICATION_REQUIRED",
        get("/api/platform/organizations", admin));
    jdbcTemplate.update("UPDATE identity.platform_admins SET active = true");
    ok(200, get("/api/platform/organizations", admin));

    // --- closing is the owner's, and ends user management
    ok(200, post("/api/organizations/" + a + "/closure", ownerA, ""));
    refused(409, "ORGANIZATION_CLOSED",
        post("/api/users", ownerA, user(email("late"), "STAFF", hqA)));
    refused(409, "ORGANIZATION_CLOSED", get("/api/customers", ownerA));
    refused(409, "ORGANIZATION_CLOSED", get("/api/suppliers", ownerA));
  }

  @Test
  void shouldKeepEachTenantsCatalogToItsOwnerAndManagers() throws Exception {
    String emailA = email("catalog-a");
    String emailB = email("catalog-b");
    String a = register(emailA).get("organizationId").asString();
    JsonNode orgB = register(emailB);
    String b = orgB.get("organizationId").asString();
    String ownerA = token("quine", "quine-dev-cli", emailA, PASSWORD);
    String ownerB = token("quine", "quine-dev-cli", emailB, PASSWORD);
    String admin = token("quine-platform", "quine-platform-dev-cli",
        "admin@quine.local", ADMIN_PASSWORD);
    String cement = "{\"sku\":\"ciment-50kg\",\"name\":\"Ciment 50 kg\",\"unit\":\"BAG\"}";

    refused(409, "ORGANIZATION_PENDING_VALIDATION",
        post("/api/products", ownerA, cement));
    refused(409, "ORGANIZATION_PENDING_VALIDATION",
        get("/api/products", ownerA));
    ok(200, post("/api/platform/organizations/" + a + "/activation", admin, ""));
    ok(200, post("/api/platform/organizations/" + b + "/activation", admin, ""));

    JsonNode created = ok(201, post("/api/products", ownerA, cement));
    String productPath = "/api/products/" + created.get("productId").asString();
    assertThat(created.get("sku").asString()).isEqualTo("CIMENT-50KG");
    refused(409, "PRODUCT_SKU_ALREADY_EXISTS",
        post("/api/products", ownerA, cement));
    assertThat(ok(200, get(productPath, ownerA))).isEqualTo(created);

    // Another tenant: same SKU allowed, this product unknown.
    ok(201, post("/api/products", ownerB, cement));
    refused(404, "PRODUCT_NOT_FOUND", get(productPath, ownerB));
    assertThat(ok(200, get("/api/products", ownerB)).get("totalElements").asInt())
        .isEqualTo(1);

    String hqA = ok(200, get("/api/organization", ownerA))
        .get("headquartersId").asString();
    String managerEmail = email("catalog-manager");
    String staffEmail = email("catalog-staff");
    ok(201, post("/api/users", ownerA, user(managerEmail, "MANAGER", hqA)));
    ok(201, post("/api/users", ownerA, user(staffEmail, "STAFF", hqA)));
    String manager = token("quine", "quine-dev-cli", managerEmail, PASSWORD);
    String staff = token("quine", "quine-dev-cli", staffEmail, PASSWORD);
    ok(200, get(productPath, manager));
    ok(201, post("/api/products", manager,
        "{\"sku\":\"FER-10\",\"name\":\"Fer\",\"unit\":\"METRE\"}"));
    refused(403, "ACCESS_DENIED", get("/api/products", staff));
    refused(403, "ACCESS_DENIED", get(productPath, staff));
    refused(403, "ACCESS_DENIED", post("/api/products", staff, cement));

    // Change, deactivate, reactivate and search.
    String change = "{\"name\":\"Ciment CPJ\",\"unit\":\"BAG\",\"version\":0}";
    refused(403, "ACCESS_DENIED", put(productPath, staff, change));
    refused(403, "ACCESS_DENIED", post(productPath + "/deactivation", staff, ""));
    refused(404, "PRODUCT_NOT_FOUND", put(productPath, ownerB, change));
    assertThat(ok(200, put(productPath, manager, change)).get("version").asInt())
        .isEqualTo(1);
    refused(409, "CONCURRENT_MODIFICATION", put(productPath, ownerA, change));
    ok(200, post(productPath + "/deactivation", manager, ""));
    refused(409, "PRODUCT_ALREADY_INACTIVE",
        post(productPath + "/deactivation", ownerA, ""));
    assertThat(ok(200, get("/api/products?status=INACTIVE&q=cpj", ownerA))
        .get("totalElements").asInt()).isEqualTo(1);
    ok(200, post(productPath + "/reactivation", manager, ""));
    refused(401, "TENANT_NOT_RESOLVED", get("/api/products", admin));

    // Bulk import, on a real server: the size limits only exist there.
    String imports = "/api/products/imports";
    String file = "sku;name;unit\nIMP-1;Sable;KG\nFER-10;Fer;METRE\n";
    refused(403, "ACCESS_DENIED", upload(imports, staff, file));
    refused(401, "TENANT_NOT_RESOLVED", upload(imports, null, file));
    assertThat(ok(200, upload(imports + "/preview", manager, file))
        .get("createdCount").asInt()).isEqualTo(1);
    assertThat(ok(200, upload(imports, manager, file))
        .get("skippedCount").asInt()).isEqualTo(1);
    assertThat(ok(200, upload(imports, ownerA, file))
        .get("createdCount").asInt()).isZero();
    refused(400, "VALIDATION_FAILED", post(imports, ownerA, "{}"));
    refused(422, "IMPORT_HAS_INVALID_ROWS",
        upload(imports, ownerA, "sku;name;unit\na;n;TON\n"));
    // Just under 5 MB is accepted: Spring's own default would stop at 1 MB.
    assertThat(ok(200, upload(imports + "/preview", ownerA,
        "sku;name;unit\nBIG-1;n;BAG\n" + "\n".repeat(4_900_000)))
        .get("createdCount").asInt()).isEqualTo(1);
    // Over 5 MB for the file, then over 6 MB for the request.
    for (int megabytes : new int[] {5, 7}) {
      refused(413, "IMPORT_FILE_TOO_LARGE",
          upload(imports, ownerA, "x".repeat(megabytes * 1024 * 1024 + 1)));
    }

    ok(200, post("/api/platform/organizations/" + a + "/suspension", admin,
        "{\"reason\":\"test\"}"));
    refused(409, "ORGANIZATION_SUSPENDED", get(productPath, ownerA));
    refused(409, "ORGANIZATION_SUSPENDED", upload(imports, ownerA, file));
    refused(409, "ORGANIZATION_SUSPENDED", put(productPath, ownerA, change));
    refused(409, "ORGANIZATION_SUSPENDED",
        post(productPath + "/deactivation", ownerA, ""));
    ok(200, post("/api/platform/organizations/" + a + "/reinstatement", admin, ""));
    assertThat(ok(200, get("/api/products", ownerA)).get("totalElements").asInt())
        .isEqualTo(3);
  }

  @Test
  void shouldRefuseEveryTokenThatIsNotOurs() throws Exception {
    String email = email("owner");
    register(email);
    String token = token("quine", "quine-dev-cli", email, PASSWORD);

    HttpResponse<String> anonymous = get("/api/me", null);
    refused(401, "TENANT_NOT_RESOLVED", anonymous);
    assertThat(anonymous.headers().firstValue("WWW-Authenticate"))
        .contains("Bearer realm=\"quine-erp\"");
    refused(401, "TENANT_NOT_RESOLVED", get("/api/me", "not-a-token"));
    refused(401, "TENANT_NOT_RESOLVED",
        get("/api/me", token.substring(0, token.length() - 8) + "AAAAAAAA"));
    // Signed by our realm, but not issued for this API.
    String provisioner = form("quine", Map.of(
        "grant_type", "client_credentials",
        "client_id", "quine-provisioner",
        "client_secret", PROVISIONER_SECRET));
    refused(401, "TENANT_NOT_RESOLVED", get("/api/me", provisioner));
    refused(401, "TENANT_NOT_RESOLVED",
        get("/api/me?access_token=" + token, null));
    // 401 comes before validation.
    refused(401, "TENANT_NOT_RESOLVED", post("/api/users", null, "{}"));
    refused(400, "VALIDATION_FAILED", post("/api/users", token, "{}"));
  }

  /** A route added without thinking about access is still closed. */
  @Test
  void shouldRequireATokenOnEveryRouteButRegistration() throws Exception {
    int checked = 0;
    for (var mapping : requestMappingHandlerMapping.getHandlerMethods().keySet()) {
      for (String pattern : mapping.getPatternValues()) {
        for (RequestMethod method : mapping.getMethodsCondition().getMethods()) {
          if (pattern.equals("/api/organizations") && method == RequestMethod.POST
              || !pattern.startsWith("/api/")) {
            continue;
          }
          String path = pattern.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
          assertThat(send(method.name(), path, null, "{}").statusCode())
              .as("%s %s", method, pattern)
              .isEqualTo(401);
          checked++;
        }
      }
    }
    assertThat(checked).isGreaterThanOrEqualTo(10);
  }

  // --- helpers

  private static String registration(String legalName, String email) {
    return """
        {"organizationName":"Quincaillerie","legalName":"%s","currencyCode":"XOF",\
        "headquartersCode":"HQ","headquartersName":"Siege",\
        "ownerEmail":"%s","ownerPassword":"%s"}
        """.formatted(legalName, email, PASSWORD);
  }

  private JsonNode register(String email) throws Exception {
    return ok(201, post("/api/organizations", null, """
        {"organizationName":"Quincaillerie","legalName":"Quincaillerie %s",
         "currencyCode":"XOF","headquartersCode":"HQ-1","headquartersName":"HQ",
         "ownerEmail":"%s","ownerPassword":"%s"}
        """.formatted(UUID.randomUUID(), email, PASSWORD)));
  }

  private static String user(String email, String role, String storeId) {
    return """
        {"email":"%s","password":"%s","role":"%s","storeIds":["%s"]}
        """.formatted(email, PASSWORD, role, storeId);
  }

  private java.util.List<String> storeIds(String token) throws Exception {
    return ok(200, get("/api/me/stores", token)).get("stores").valueStream()
        .map(store -> store.get("storeId").asString())
        .toList();
  }

  private JsonNode ok(int status, HttpResponse<String> response) {
    assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
    return json.readTree(response.body());
  }

  private void refused(int status, String code, HttpResponse<String> response) {
    assertThat(ok(status, response).get("code").asString()).isEqualTo(code);
  }

  private HttpResponse<String> get(String path, String token) throws Exception {
    return send("GET", path, token, null);
  }

  private HttpResponse<String> post(String path, String token, String body)
      throws Exception {
    return send("POST", path, token, body);
  }

  private HttpResponse<String> put(String path, String token, String body)
      throws Exception {
    return send("PUT", path, token, body);
  }

  private HttpResponse<String> upload(String path, String token, String content)
      throws Exception {
    String body = "--boundary\r\n"
        + "Content-Disposition: form-data; name=\"file\"; filename=\"p.csv\"\r\n"
        + "Content-Type: text/csv\r\n\r\n"
        + content + "\r\n--boundary--\r\n";
    HttpRequest.Builder request = HttpRequest
        .newBuilder(URI.create("http://localhost:" + port + path))
        .header("Content-Type", "multipart/form-data; boundary=boundary")
        .POST(HttpRequest.BodyPublishers.ofString(body));
    if (token != null) {
      request.header("Authorization", "Bearer " + token);
    }
    return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> send(
      String method, String path, String token, String body
  ) throws IOException, InterruptedException {
    HttpRequest.Builder request = HttpRequest
        .newBuilder(URI.create("http://localhost:" + port + path))
        .header("Content-Type", "application/json")
        .method(method, body == null
            ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(body));
    if (token != null) {
      request.header("Authorization", "Bearer " + token);
    }
    return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  private String token(String realm, String client, String user, String password)
      throws Exception {
    return form(realm, Map.of("grant_type", "password", "client_id", client,
        "username", user, "password", password));
  }

  private String form(String realm, Map<String, String> fields)
      throws Exception {
    String body = fields.entrySet().stream()
        .map(field -> field.getKey() + "="
            + URLEncoder.encode(field.getValue(), StandardCharsets.UTF_8))
        .collect(Collectors.joining("&"));
    HttpResponse<String> response = http.send(
        HttpRequest.newBuilder(URI.create(
                realm(realm) + "/protocol/openid-connect/token"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build(),
        HttpResponse.BodyHandlers.ofString());
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    return json.readTree(response.body()).get("access_token").asString();
  }

  private static String keycloak() {
    return "http://" + KEYCLOAK.getHost() + ":" + KEYCLOAK.getMappedPort(8080);
  }

  private static String realm(String name) {
    return keycloak() + "/realms/" + name;
  }

  private static String email(String prefix) {
    return prefix + "-" + UUID.randomUUID() + "@example.com";
  }
}
