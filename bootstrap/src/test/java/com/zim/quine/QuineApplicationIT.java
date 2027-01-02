package com.zim.quine;

import com.zim.identity.application.command.CreateOwnerCommand;
import com.zim.identity.application.handler.CreateOwnerHandler;
import com.zim.identity.application.result.CreateOwnerResult;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.testsupport.FakeIdentityProvider;
import org.springframework.context.annotation.Import;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The whole application against a real Postgres: both modules migrate their
 * own schema, Hibernate validates both sets of entities, and the identity
 * handler works through the real wiring.
 */
@SpringBootTest(classes = QuineApplication.class)
@org.junit.jupiter.api.extension.ExtendWith(
    org.springframework.boot.test.system.OutputCaptureExtension.class)
@Import(FakeIdentityProvider.Configuration.class)
class QuineApplicationIT {

  @DynamicPropertySource
  static void configurePostgres(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", PostgresContainerSupport.POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", PostgresContainerSupport.POSTGRES::getUsername);
    registry.add("spring.datasource.password", PostgresContainerSupport.POSTGRES::getPassword);
  }

  @Autowired
  JdbcTemplate jdbcTemplate;

  @Autowired
  CreateOwnerHandler createOwnerHandler;

  @Autowired
  org.springframework.context.ApplicationContext applicationContext;

  /**
   * T7b-0 AC5 on the real application context: exactly one generic advice,
   * no exception type handled by two advices, and every module advice ordered
   * before the generic one.
   */
  @Test
  void shouldMapEachExceptionThroughExactlyOneAdviceInTheRealContext() {
    com.zim.shared.web.testing.AdviceAssertions
        .assertOneMappingPerException(applicationContext);
  }

  @Test
  void shouldGiveEachModuleItsOwnSchemaAndMigrationHistory() {
    assertThat(tablesIn("organization"))
        .contains("organizations", "stores", "flyway_schema_history");
    assertThat(tablesIn("identity"))
        .contains("users", "store_memberships", "flyway_schema_history");
    assertThat(tablesIn("catalog"))
        .contains("products", "flyway_schema_history");
    assertThat(tablesIn("customer"))
        .contains("customers", "customer_code_counters",
            "flyway_schema_history");
    assertThat(tablesIn("supplier"))
        .contains("suppliers", "supplier_code_counters",
            "flyway_schema_history");
  }

  /** The other search_key functions are copies of catalog's. */
  @Test
  void shouldFoldTextTheSameWayInEverySchema() {
    assertThat(jdbcTemplate.queryForObject(
        "SELECT count(*) FROM generate_series(1, 65535) g "
            + "WHERE g NOT BETWEEN 55296 AND 57343 "
            + "AND catalog.search_key(chr(g)) "
            + "IS DISTINCT FROM customer.search_key(chr(g))",
        Integer.class)).isZero();
    assertThat(jdbcTemplate.queryForObject(
        "SELECT count(*) FROM generate_series(1, 65535) g "
            + "WHERE g NOT BETWEEN 55296 AND 57343 "
            + "AND catalog.search_key(chr(g)) "
            + "IS DISTINCT FROM supplier.search_key(chr(g))",
        Integer.class)).isZero();
  }

  /** The database's error detail would carry the phone number. */
  @Test
  void shouldNotLogThePhoneOfARefusedDuplicate(
      org.springframework.boot.test.system.CapturedOutput output
  ) {
    var repository = applicationContext.getBean(
        com.zim.customer.domain.repository.CustomerRepository.class);
    TenantId tenant = TenantId.generate();
    repository.add(customer(tenant, "A"));

    org.assertj.core.api.Assertions.assertThatThrownBy(
        () -> repository.add(customer(tenant, "B")))
        .extracting("code").isEqualTo("CUSTOMER_PHONE_ALREADY_EXISTS");

    // The same through an update.
    var other = customer(tenant, "C", "+221770004343");
    repository.add(other);
    org.assertj.core.api.Assertions.assertThatThrownBy(() ->
        new org.springframework.transaction.support.TransactionTemplate(
            applicationContext.getBean(
                org.springframework.transaction.PlatformTransactionManager.class))
            .executeWithoutResult(status -> {
              var stored = repository.findById(tenant, other.id()).orElseThrow();
              stored.changeDetails(stored.version(),
                  customer(tenant, "D").details(), stored.createdBy(),
                  UUID.randomUUID(), java.time.Instant.now());
              repository.update(stored);
            }))
        .extracting("code").isEqualTo("CUSTOMER_PHONE_ALREADY_EXISTS");

    assertThat(output.getAll())
        .contains("uk_customers_tenant_phone")
        .doesNotContain("221770004242");
  }

  @Test
  void shouldNotLogThePhoneOfARefusedSupplierDuplicate(
      org.springframework.boot.test.system.CapturedOutput output
  ) {
    var repository = applicationContext.getBean(
        com.zim.supplier.domain.repository.SupplierRepository.class);
    TenantId tenant = TenantId.generate();
    repository.add(supplier(tenant, "A"));

    org.assertj.core.api.Assertions.assertThatThrownBy(
        () -> repository.add(supplier(tenant, "B")))
        .extracting("code").isEqualTo("SUPPLIER_PHONE_ALREADY_EXISTS");

    assertThat(output.getAll())
        .contains("uk_suppliers_tenant_phone")
        .doesNotContain("221770005252");
  }

  private static com.zim.supplier.domain.model.Supplier supplier(
      TenantId tenant, String code
  ) {
    return com.zim.supplier.domain.model.Supplier.create(
        new com.zim.supplier.domain.valueobject.SupplierId(UUID.randomUUID()),
        tenant,
        new com.zim.supplier.domain.valueobject.SupplierCode(code),
        new com.zim.supplier.domain.model.SupplierDetails(
            new com.zim.supplier.domain.valueobject.SupplierName("Sow"),
            new com.zim.shared.value.PhoneNumber("+221770005252"),
            null, null, null, null, null, null, null),
        new com.zim.shared.actor.ActorId(UUID.randomUUID()),
        UUID.randomUUID(), java.time.Instant.now());
  }

  private static com.zim.customer.domain.model.Customer customer(
      TenantId tenant, String code
  ) {
    return customer(tenant, code, "+221770004242");
  }

  private static com.zim.customer.domain.model.Customer customer(
      TenantId tenant, String code, String phone
  ) {
    return com.zim.customer.domain.model.Customer.create(
        new com.zim.customer.domain.valueobject.CustomerId(UUID.randomUUID()),
        tenant,
        new com.zim.customer.domain.valueobject.CustomerCode(code),
        new com.zim.customer.domain.model.CustomerDetails(
            com.zim.customer.domain.model.CustomerType.INDIVIDUAL,
            new com.zim.customer.domain.valueobject.CustomerName("Awa"),
            new com.zim.shared.value.PhoneNumber(phone),
            null, null, null, null, null),
        new com.zim.shared.actor.ActorId(UUID.randomUUID()),
        UUID.randomUUID(), java.time.Instant.now());
  }

  @Test
  void shouldCreateAnOwnerThroughTheRealWiring() {
    TenantId tenant = TenantId.generate();
    String email = "owner-" + UUID.randomUUID() + "@example.com";

    CreateOwnerResult result = createOwnerHandler.handle(
        new CreateOwnerCommand(tenant, StoreId.generate(), email, "S3cret-Passw0rd!")
    );

    String subject = jdbcTemplate.queryForObject(
        "SELECT identity_subject FROM identity.users WHERE id = ?",
        String.class,
        result.userId()
    );
    assertThat(subject).isNotBlank();
  }

  @Autowired
  PlatformTransactionManager transactionManager;

  /**
   * Registration (T7c) will call the handler inside its own transaction, so a
   * failed owner creation must undo what that transaction wrote before it.
   */
  @Test
  void shouldRollBackTheCallersWritesWhenOwnerCreationFails() {
    String taken = unique("taken");
    createOwnerHandler.handle(
        new CreateOwnerCommand(TenantId.generate(), StoreId.generate(), taken, PASSWORD)
    );
    UUID markerId = UUID.randomUUID();

    assertThatThrownBy(() -> new TransactionTemplate(transactionManager)
        .executeWithoutResult(status -> {
          jdbcTemplate.update(
              "INSERT INTO identity.users "
                  + "(id, tenant_id, email, identity_subject, role, created_at) "
                  + "VALUES (?, ?, ?, ?, 'STAFF', now())",
              markerId, UUID.randomUUID(), unique("marker"),
              markerId.toString()
          );
          createOwnerHandler.handle(
              new CreateOwnerCommand(TenantId.generate(), StoreId.generate(), taken, PASSWORD)
          );
        }))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code")
        .isEqualTo("EMAIL_ALREADY_EXISTS");

    assertThat(jdbcTemplate.queryForObject(
        "SELECT count(*) FROM identity.users WHERE id = ?",
        Integer.class,
        markerId
    )).isZero();
  }

  /** Two owners for one tenant: the database lets exactly one in. */
  @Test
  void shouldAllowOnlyOneOwnerPerTenantUnderConcurrency() throws Exception {
    for (int round = 0; round < 15; round++) {
      TenantId tenant = TenantId.generate();

      List<Object> outcomes = runConcurrently(
          () -> createOwnerHandler.handle(
              new CreateOwnerCommand(tenant, StoreId.generate(), unique("a"), PASSWORD)),
          () -> createOwnerHandler.handle(
              new CreateOwnerCommand(tenant, StoreId.generate(), unique("b"), PASSWORD))
      );

      assertThat(codesOfFailures(outcomes))
          .containsExactly("TENANT_ALREADY_HAS_OWNER");
      assertThat(outcomes).filteredOn(CreateOwnerResult.class::isInstance)
          .hasSize(1);
    }
  }

  /** Two tenants registering the same e-mail: exactly one wins. */
  @Test
  void shouldAllowOnlyOneUserPerEmailUnderConcurrency() throws Exception {
    for (int round = 0; round < 15; round++) {
      String email = unique("race");

      List<Object> outcomes = runConcurrently(
          () -> createOwnerHandler.handle(
              new CreateOwnerCommand(TenantId.generate(), StoreId.generate(), email, PASSWORD)),
          () -> createOwnerHandler.handle(
              new CreateOwnerCommand(TenantId.generate(), StoreId.generate(), email, PASSWORD))
      );

      assertThat(codesOfFailures(outcomes))
          .containsExactly("EMAIL_ALREADY_EXISTS");
      assertThat(outcomes).filteredOn(CreateOwnerResult.class::isInstance)
          .hasSize(1);
    }
  }

  /** Releases both calls together; returns each result or its exception. */
  private static List<Object> runConcurrently(
      Callable<CreateOwnerResult> first,
      Callable<CreateOwnerResult> second
  ) throws Exception {
    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch start = new CountDownLatch(1);
    try {
      List<Future<Object>> futures = new ArrayList<>();
      for (Callable<CreateOwnerResult> call : List.of(first, second)) {
        futures.add(executor.submit(() -> {
          start.await();
          try {
            return (Object) call.call();
          } catch (Exception exception) {
            return exception;
          }
        }));
      }
      start.countDown();
      List<Object> outcomes = new ArrayList<>();
      for (Future<Object> future : futures) {
        outcomes.add(future.get());
      }
      return outcomes;
    } finally {
      executor.shutdownNow();
    }
  }

  private static List<String> codesOfFailures(List<Object> outcomes) {
    return outcomes.stream()
        .filter(Exception.class::isInstance)
        .map(outcome -> ((BusinessRuleViolationException) outcome).code())
        .toList();
  }

  private static String unique(String prefix) {
    return prefix + "-" + UUID.randomUUID() + "@example.com";
  }

  private static final String PASSWORD = "S3cret-Passw0rd!";

  private List<String> tablesIn(String schema) {
    return jdbcTemplate.queryForList(
        "SELECT table_name FROM information_schema.tables "
            + "WHERE table_schema = ?",
        String.class,
        schema
    );
  }
}
