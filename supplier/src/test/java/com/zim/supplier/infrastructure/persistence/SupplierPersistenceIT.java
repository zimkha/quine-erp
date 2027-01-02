package com.zim.supplier.infrastructure.persistence;

import com.zim.supplier.application.command.CreateSupplierCommand;
import com.zim.supplier.application.handler.CreateSupplierHandler;
import com.zim.supplier.application.query.ListSuppliersQuery;
import com.zim.supplier.application.result.SupplierPage;
import com.zim.supplier.application.result.SupplierResult;
import com.zim.supplier.domain.model.SupplierStatus;
import com.zim.supplier.domain.valueobject.SupplierId;
import com.zim.supplier.infrastructure.persistence.adapteur.SupplierCodeSequenceAdapter;
import com.zim.supplier.infrastructure.persistence.adapteur.SupplierReaderAdapter;
import com.zim.supplier.infrastructure.persistence.adapteur.SupplierRepositoryAdapter;
import com.zim.supplier.infrastructure.persistence.mapper.SupplierPersistenceMapper;
import com.zim.supplier.infrastructure.persistence.repository.SpringDataSupplierRepository;
import com.zim.supplier.infrastructure.persistence.support.PostgresIntegrationTest;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/** Real transactions: every test uses its own tenants and commits. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SupplierPersistenceIT extends PostgresIntegrationTest {

  @Autowired
  SpringDataSupplierRepository springData;

  @Autowired
  JdbcTemplate jdbc;

  @Autowired
  PlatformTransactionManager transactionManager;

  private final SupplierPersistenceMapper mapper =
      new SupplierPersistenceMapper();
  private final TenantId tenant = TenantId.generate();

  private SupplierRepositoryAdapter repository;
  private CreateSupplierHandler create;

  @BeforeEach
  void setUp() {
    repository = new SupplierRepositoryAdapter(springData, mapper);
    create = new CreateSupplierHandler(repository, asked -> { },
        new SupplierCodeSequenceAdapter(jdbc),
        () -> new SupplierId(UUID.randomUUID()), UUID::randomUUID,
        () -> Instant.now().truncatedTo(ChronoUnit.MICROS), events -> { });
  }

  @Test
  void shouldReadBackEveryFieldOnlyWithinTheTenant() {
    ActorId actor = new ActorId(UUID.randomUUID());
    SupplierResult created = run(new CreateSupplierCommand(tenant, actor,
        "gros-1", "Diop SARL", "+221 77 000 00 01",
        "Contact@Diop.sn", "Rue 1", "Thiès", "Sénégal", "NINEA-1", new BigDecimal("30"), "a\nb"));

    assertThat(created).extracting(SupplierResult::code,
            SupplierResult::name, SupplierResult::phone, SupplierResult::email,
            SupplierResult::address, SupplierResult::city,
            SupplierResult::country, SupplierResult::paymentTermDays,
            SupplierResult::taxIdentifier, SupplierResult::note)
        .containsExactly("GROS-1", "Diop SARL", "+221770000001",
            "contact@diop.sn", "Rue 1", "Thiès", "Sénégal", 30, "NINEA-1", "a\nb");
    var found = repository
        .findById(tenant, new SupplierId(created.supplierId())).orElseThrow();
    assertThat(SupplierResult.from(found)).isEqualTo(created);
    assertThat(found.createdBy()).isEqualTo(actor);
    assertThat(created.version()).isZero();
    assertThat(repository.findById(
        TenantId.generate(), new SupplierId(created.supplierId()))).isEmpty();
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
        .containsExactlyInAnyOrder("A", "FOU-000001", "FOU-000002");
    assertThat(codes(other))
        .containsExactlyInAnyOrder("A", "FOU-000001", "FOU-000002");
  }

  @Test
  void shouldGiveTheNumberBackWhenTheCreationIsRolledBack() {
    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
      create.handle(command(tenant, null, "Annulé", null, null));
      status.setRollbackOnly();
    });

    assertThat(run(command(tenant, null, "Gardé", null, null)).code())
        .isEqualTo("FOU-000001");
  }

  @Test
  void shouldNumberConcurrentCreationsWithoutAnyFailure() throws Exception {
    List<String> outcomes = atOnce(12,
        i -> command(tenant, null, "N" + i, null, null));

    assertThat(outcomes).doesNotHaveDuplicates().hasSize(12)
        .allMatch(code -> code.startsWith("FOU-"));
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
      assertThat(sameCode).filteredOn("SUPPLIER_CODE_ALREADY_EXISTS"::equals)
          .hasSize(5);
      assertThat(samePhone).filteredOn(o -> o.startsWith("FOU-")).hasSize(1);
      assertThat(samePhone).filteredOn("SUPPLIER_PHONE_ALREADY_EXISTS"::equals)
          .hasSize(5);
    }
  }

  @Test
  void shouldSearchWhateverCaseAccentsAndPhoneWriting() {
    TenantId other = TenantId.generate();
    run(command(tenant, "DIOP-1", "Awa Diop", "+221771234567", "Thiès"));
    run(command(tenant, "B_1", "Bâ 100%", "+33612345678", "Dakar"));
    run(new CreateSupplierCommand(tenant, actor(), null,
        "Éts Fall", null, "fall@exemple.sn", null, null, null, null, null, null));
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
    run(new CreateSupplierCommand(tenant, actor(), "D", "abc",
        null, null, null, null, null, null, null, null));
    run(command(TenantId.generate(), "E", "Autre", null, "Thiès"));

    assertThat(find(null, null, null, 0, 20).items())
        .extracting(SupplierResult::code).containsExactly("D", "A", "C", "B");
    assertThat(find(null, null, "thies", 0, 20).items())
        .extracting(SupplierResult::code).containsExactly("C", "B");
    assertThat(find(null, null, "thie", 0, 20).items()).isEmpty();
    assertThat(find(null, null, "\u0301", 0, 20).items()).isEmpty();
    assertThat(find(null, SupplierStatus.INACTIVE, null, 0, 20).items())
        .isEmpty();
    // A full page: only then is the count query run.
    SupplierPage page = find("emile", SupplierStatus.ACTIVE, null, 0, 1);
    assertThat(page.totalElements()).isEqualTo(2);
    assertThat(page.items()).extracting(SupplierResult::code)
        .containsExactly("A");
    SupplierPage beyond = find(null, null, null, 9, 2);
    assertThat(beyond.items()).isEmpty();
    assertThat(beyond.totalElements()).isEqualTo(4);
  }

  private List<String> search(String text) {
    return find(text, null, null, 0, 20).items().stream()
        .map(SupplierResult::name).toList();
  }

  private SupplierPage find(
      String text, SupplierStatus status, String city,
      int page, int size
  ) {
    return new SupplierReaderAdapter(springData, mapper).find(
        new ListSuppliersQuery(tenant, text, status, city, page, size));
  }

  private List<String> codes(TenantId owner) {
    return jdbc.queryForList(
        "SELECT code FROM supplier.suppliers WHERE tenant_id = ?",
        String.class, owner.value());
  }

  private static ActorId actor() {
    return new ActorId(UUID.randomUUID());
  }

  private static CreateSupplierCommand command(
      TenantId owner, String code, String name, String phone, String city
  ) {
    return new CreateSupplierCommand(owner, actor(), code, name, phone,
        null, null, city, null, null, null, null);
  }

  private SupplierResult run(CreateSupplierCommand command) {
    return new TransactionTemplate(transactionManager)
        .execute(status -> create.handle(command));
  }

  /** The code of each success, or the refusal's code. */
  private List<String> atOnce(
      int count, java.util.function.IntFunction<CreateSupplierCommand> commands
  ) throws Exception {
    ExecutorService threads = Executors.newFixedThreadPool(count);
    CountDownLatch start = new CountDownLatch(1);
    try {
      List<Future<String>> running = new ArrayList<>();
      for (int i = 0; i < count; i++) {
        CreateSupplierCommand command = commands.apply(i);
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
