package com.zim.customer.infrastructure.persistence;

import com.zim.customer.application.command.CreateCustomerCommand;
import com.zim.customer.application.command.DeactivateCustomerCommand;
import com.zim.customer.application.command.UpdateCustomerCommand;
import com.zim.customer.application.exception.CustomerNotFoundException;
import com.zim.customer.application.handler.CreateCustomerHandler;
import com.zim.customer.application.handler.DeactivateCustomerHandler;
import com.zim.customer.application.handler.UpdateCustomerHandler;
import com.zim.customer.application.query.ListCustomersQuery;
import com.zim.customer.application.result.CustomerPage;
import com.zim.customer.application.result.CustomerResult;
import com.zim.customer.domain.model.CustomerStatus;
import com.zim.customer.domain.model.CustomerType;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.customer.infrastructure.persistence.adapteur.CustomerCodeSequenceAdapter;
import com.zim.customer.infrastructure.persistence.adapteur.CustomerReaderAdapter;
import com.zim.customer.infrastructure.persistence.adapteur.CustomerRepositoryAdapter;
import com.zim.customer.infrastructure.persistence.mapper.CustomerPersistenceMapper;
import com.zim.customer.infrastructure.persistence.repository.SpringDataCustomerRepository;
import com.zim.customer.infrastructure.persistence.support.PostgresIntegrationTest;
import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real transactions: every test uses its own tenants and commits. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CustomerPersistenceIT extends PostgresIntegrationTest {

  @Autowired
  SpringDataCustomerRepository springData;

  @Autowired
  JdbcTemplate jdbc;

  @Autowired
  PlatformTransactionManager transactionManager;

  private final CustomerPersistenceMapper mapper =
      new CustomerPersistenceMapper();
  private final TenantId tenant = TenantId.generate();

  private CustomerRepositoryAdapter repository;
  private CreateCustomerHandler create;

  @BeforeEach
  void setUp() {
    repository = new CustomerRepositoryAdapter(springData, mapper);
    create = new CreateCustomerHandler(repository, asked -> { },
        new CustomerCodeSequenceAdapter(jdbc),
        () -> new CustomerId(UUID.randomUUID()), UUID::randomUUID,
        () -> Instant.now().truncatedTo(ChronoUnit.MICROS), events -> { });
  }

  @Test
  void shouldReadBackEveryFieldOnlyWithinTheTenant() {
    ActorId actor = new ActorId(UUID.randomUUID());
    CustomerResult created = run(new CreateCustomerCommand(tenant, actor,
        "gros-1", "COMPANY", "Diop SARL", "+221 77 000 00 01",
        "Contact@Diop.sn", "Rue 1", "Thiès", "NINEA-1", "a\nb"));

    assertThat(created).extracting(CustomerResult::code, CustomerResult::type,
            CustomerResult::name, CustomerResult::phone, CustomerResult::email,
            CustomerResult::address, CustomerResult::city,
            CustomerResult::taxIdentifier, CustomerResult::note)
        .containsExactly("GROS-1", "COMPANY", "Diop SARL", "+221770000001",
            "contact@diop.sn", "Rue 1", "Thiès", "NINEA-1", "a\nb");
    var found = repository
        .findById(tenant, new CustomerId(created.customerId())).orElseThrow();
    assertThat(CustomerResult.from(found)).isEqualTo(created);
    assertThat(found.createdBy()).isEqualTo(actor);
    assertThat(created.version()).isZero();
    assertThat(repository.findById(
        TenantId.generate(), new CustomerId(created.customerId()))).isEmpty();
  }

  @Test
  void shouldKeepCodesAndPhonesUniquePerTenantOnly() {
    TenantId other = TenantId.generate();
    for (TenantId owner : new TenantId[] {tenant, other}) {
      run(command(owner, "A", "Un", "+221770000002", null));
      run(command(owner, null, "Sans", null, null));
      run(command(owner, null, "Sans", null, null));
    }

    assertThat(codes(tenant))
        .containsExactlyInAnyOrder("A", "CLI-000001", "CLI-000002");
    assertThat(codes(other))
        .containsExactlyInAnyOrder("A", "CLI-000001", "CLI-000002");
  }

  @Test
  void shouldGiveTheNumberBackWhenTheCreationIsRolledBack() {
    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
      create.handle(command(tenant, null, "Annulé", null, null));
      status.setRollbackOnly();
    });

    assertThat(run(command(tenant, null, "Gardé", null, null)).code())
        .isEqualTo("CLI-000001");
  }

  @Test
  void shouldNumberConcurrentCreationsWithoutAnyFailure() throws Exception {
    List<String> outcomes = atOnce(12,
        i -> command(tenant, null, "N" + i, null, null));

    assertThat(outcomes).doesNotHaveDuplicates().hasSize(12)
        .allMatch(code -> code.startsWith("CLI-"));
  }

  @Test
  void shouldLetOnlyOneOfConcurrentDuplicatesSucceed() throws Exception {
    for (int round = 0; round < 5; round++) {
      String code = "R" + round;
      String phone = "+22177100000" + round;

      List<String> sameCode =
          atOnce(6, i -> command(tenant, code, "c", null, null));
      List<String> samePhone = atOnce(6, i -> command(tenant, null, "p",
          i % 2 == 0 ? phone : "00" + phone.substring(1), null));

      assertThat(sameCode).filteredOn(code::equals).hasSize(1);
      assertThat(sameCode).filteredOn("CUSTOMER_CODE_ALREADY_EXISTS"::equals)
          .hasSize(5);
      assertThat(samePhone).filteredOn(o -> o.startsWith("CLI-")).hasSize(1);
      assertThat(samePhone).filteredOn("CUSTOMER_PHONE_ALREADY_EXISTS"::equals)
          .hasSize(5);
    }
  }

  @Test
  void shouldSearchWhateverCaseAccentsAndPhoneWriting() {
    TenantId other = TenantId.generate();
    run(command(tenant, "DIOP-1", "Awa Diop", "+221771234567", "Thiès"));
    run(command(tenant, "B_1", "Bâ 100%", "+33612345678", "Dakar"));
    run(new CreateCustomerCommand(tenant, actor(), null, "COMPANY",
        "Éts Fall", null, "fall@exemple.sn", null, null, null, null));
    run(command(other, "ZZZ", "Moussa Autre", "+221779999999", "Kaolack"));

    assertThat(search("DÏOP")).containsExactly("Awa Diop");
    assertThat(search("diop-")).containsExactly("Awa Diop");
    assertThat(search("77 123 45 67")).containsExactly("Awa Diop");
    assertThat(search("00221 77 123")).containsExactly("Awa Diop");
    assertThat(search("06 12 34 56 78")).containsExactly("Bâ 100%");
    assertThat(search("FALL@")).containsExactly("Éts Fall");
    assertThat(search("%")).containsExactly("Bâ 100%");
    assertThat(search("_")).containsExactly("Bâ 100%");
    for (String nothing : new String[] {"\u0301", "+ +", "moussa", "ZZZ",
        "779999999"}) {
      assertThat(search(nothing)).as(nothing).isEmpty();
    }
    // "00" is found in a name and a generated code, but is no pattern that
    // every number would contain: Awa Diop, who has one, is not returned.
    assertThat(search("00")).containsExactly("Bâ 100%", "Éts Fall");
  }

  @Test
  void shouldFilterSortAndPageWithinTheTenant() {
    run(command(tenant, "C", "émile", null, " THIES "));
    run(command(tenant, "B", "Zoé", null, "Thiès"));
    run(command(tenant, "A", "Emile", null, "Dakar"));
    run(new CreateCustomerCommand(tenant, actor(), "D", "COMPANY", "abc",
        null, null, null, null, null, null));
    run(command(TenantId.generate(), "E", "Autre", null, "Thiès"));

    assertThat(find(null, null, null, null, 0, 20).items())
        .extracting(CustomerResult::code).containsExactly("D", "A", "C", "B");
    assertThat(find(null, null, null, "thies", 0, 20).items())
        .extracting(CustomerResult::code).containsExactly("C", "B");
    assertThat(find(null, null, null, "thie", 0, 20).items()).isEmpty();
    assertThat(find(null, null, null, "\u0301", 0, 20).items()).isEmpty();
    assertThat(find(null, null, CustomerType.COMPANY, null, 0, 20).items())
        .extracting(CustomerResult::code).containsExactly("D");
    assertThat(find(null, CustomerStatus.INACTIVE, null, null, 0, 20).items())
        .isEmpty();
    // A full page: only then is the count query run.
    CustomerPage page = find("emile", CustomerStatus.ACTIVE,
        CustomerType.INDIVIDUAL, null, 0, 1);
    assertThat(page.totalElements()).isEqualTo(2);
    assertThat(page.items()).extracting(CustomerResult::code)
        .containsExactly("A");
    CustomerPage beyond = find(null, null, null, null, 9, 2);
    assertThat(beyond.items()).isEmpty();
    assertThat(beyond.totalElements()).isEqualTo(4);
  }

  @Test
  void shouldUpdateTheRowAndKeepItsIdentityAndCreation() {
    UUID id = run(command(tenant, "U-1", "Avant", "+221771110000", "Dakar"))
        .customerId();
    var before = row(id);
    ActorId author = actor();

    CustomerResult updated = in(() -> updater().handle(new UpdateCustomerCommand(
        tenant, author, id, "COMPANY", "Après", null, "a@b.sn", "Rue 2",
        "Thiès", "NINEA-2", "Une note", 0)));

    assertThat(updated.version()).isEqualTo(1);
    assertThat(row(id))
        .containsEntry("code", "U-1")
        .containsEntry("created_at", before.get("created_at"))
        .containsEntry("created_by", before.get("created_by"))
        .containsEntry("type", "COMPANY")
        .containsEntry("name", "Après")
        .containsEntry("phone", null)
        .containsEntry("email", "a@b.sn")
        .containsEntry("address", "Rue 2")
        .containsEntry("city", "Thiès")
        .containsEntry("tax_identifier", "NINEA-2")
        .containsEntry("note", "Une note")
        .containsEntry("updated_by", author.value());
    assertThat(before).containsEntry("updated_at", null);
    assertThat(row(id).get("updated_at")).isNotNull();
    assertThat(search("apres")).containsExactly("Après");
    assertThat(search("avant")).isEmpty();
    assertThat(find(null, null, null, "thies", 0, 20).items()).hasSize(1);
    // The number it gave up is free again.
    assertThat(run(command(tenant, "U-2", "Nouveau", "+221771110000", null))
        .phone()).isEqualTo("+221771110000");

    // Every optional field can be cleared.
    in(() -> updater().handle(new UpdateCustomerCommand(tenant, author, id,
        "INDIVIDUAL", "Après", " ", null, "", null, null, null, 1)));
    assertThat(row(id))
        .containsEntry("type", "INDIVIDUAL")
        .containsEntry("email", null)
        .containsEntry("address", null)
        .containsEntry("city", null)
        .containsEntry("tax_identifier", null)
        .containsEntry("note", null);
  }

  @Test
  void shouldKeepTheCodeAndPhoneOfAnInactiveCustomer() {
    UUID id = run(command(tenant, "I-1", "Inactif", "+221771110002", null))
        .customerId();
    UUID other = run(command(tenant, "I-2", "Autre", null, null)).customerId();

    assertThat(in(() -> new DeactivateCustomerHandler(repository, asked -> { },
        UUID::randomUUID, CustomerPersistenceIT::now, events -> { })
        .handle(new DeactivateCustomerCommand(tenant, actor(), id)))
        .version()).isEqualTo(1);

    assertThat(find(null, CustomerStatus.INACTIVE, null, null, 0, 20).items())
        .extracting(CustomerResult::code).containsExactly("I-1");
    assertThat(row(id)).containsEntry("phone", "+221771110002");
    assertThatThrownBy(() -> run(
        command(tenant, null, "Nouveau", "+221771110002", null)))
        .extracting("code").isEqualTo("CUSTOMER_PHONE_ALREADY_EXISTS");
    assertThatThrownBy(() -> run(command(tenant, "I-1", "Nouveau", null, null)))
        .extracting("code").isEqualTo("CUSTOMER_CODE_ALREADY_EXISTS");
    assertThatThrownBy(() -> in(
        () -> updater().handle(phone(other, "+221771110002", 0))))
        .extracting("code").isEqualTo("CUSTOMER_PHONE_ALREADY_EXISTS");
  }

  @Test
  void shouldNeitherShowNorReserveAnythingAcrossTenants() {
    TenantId other = TenantId.generate();
    UUID theirs = run(command(other, "T-1", "Chez eux", "+221771110003", null))
        .customerId();
    UUID mine = run(command(tenant, "T-1", "Chez moi", null, null)).customerId();

    // Their number is not taken here.
    assertThat(in(() -> updater().handle(phone(mine, "+221771110003", 0)))
        .phone()).isEqualTo("+221771110003");
    assertThatThrownBy(() -> in(
        () -> updater().handle(phone(theirs, "+221771110004", 0))))
        .isInstanceOf(CustomerNotFoundException.class);
    assertThat(row(theirs)).containsEntry("version", 0L);
  }

  private UpdateCustomerHandler updater() {
    return new UpdateCustomerHandler(repository, asked -> { },
        UUID::randomUUID, CustomerPersistenceIT::now, events -> { });
  }

  private UpdateCustomerCommand phone(UUID id, String phone, long version) {
    return new UpdateCustomerCommand(tenant, actor(), id, "INDIVIDUAL", "n",
        phone, null, null, null, null, null, version);
  }

  private <T> T in(java.util.function.Supplier<T> work) {
    return new TransactionTemplate(transactionManager)
        .execute(status -> work.get());
  }

  private Map<String, Object> row(UUID id) {
    return jdbc.queryForMap(
        "SELECT * FROM customer.customers WHERE id = ?", id);
  }

  private static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  private List<String> search(String text) {
    return find(text, null, null, null, 0, 20).items().stream()
        .map(CustomerResult::name).toList();
  }

  private CustomerPage find(
      String text, CustomerStatus status, CustomerType type, String city,
      int page, int size
  ) {
    return new CustomerReaderAdapter(springData, mapper).find(
        new ListCustomersQuery(tenant, text, status, type, city, page, size));
  }

  private List<String> codes(TenantId owner) {
    return jdbc.queryForList(
        "SELECT code FROM customer.customers WHERE tenant_id = ?",
        String.class, owner.value());
  }

  private static ActorId actor() {
    return new ActorId(UUID.randomUUID());
  }

  private static CreateCustomerCommand command(
      TenantId owner, String code, String name, String phone, String city
  ) {
    return new CreateCustomerCommand(owner, actor(), code, null, name, phone,
        null, null, city, null, null);
  }

  private CustomerResult run(CreateCustomerCommand command) {
    return new TransactionTemplate(transactionManager)
        .execute(status -> create.handle(command));
  }

  /** The code of each success, or the refusal's code. */
  private List<String> atOnce(
      int count, java.util.function.IntFunction<CreateCustomerCommand> commands
  ) throws Exception {
    ExecutorService threads = Executors.newFixedThreadPool(count);
    CountDownLatch start = new CountDownLatch(1);
    try {
      List<Future<String>> running = new ArrayList<>();
      for (int i = 0; i < count; i++) {
        CreateCustomerCommand command = commands.apply(i);
        Callable<String> creation = () -> {
          start.await();
          try {
            return run(command).code();
          } catch (BusinessRuleViolationException refused) {
            return refused.code();
          }
        };
        running.add(threads.submit(creation));
      }
      start.countDown();
      List<String> outcomes = new ArrayList<>();
      for (Future<String> outcome : running) {
        outcomes.add(outcome.get());
      }
      return outcomes;
    } finally {
      threads.shutdownNow();
    }
  }
}
