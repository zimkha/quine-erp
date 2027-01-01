package com.zim.customer.infrastructure.persistence;

import com.zim.customer.application.command.CreateCustomerCommand;
import com.zim.customer.application.command.DeactivateCustomerCommand;
import com.zim.customer.application.command.ReactivateCustomerCommand;
import com.zim.customer.application.command.UpdateCustomerCommand;
import com.zim.customer.application.handler.CreateCustomerHandler;
import com.zim.customer.application.handler.DeactivateCustomerHandler;
import com.zim.customer.application.handler.ReactivateCustomerHandler;
import com.zim.customer.application.handler.UpdateCustomerHandler;
import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.repository.CustomerRepository;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.customer.domain.valueobject.PhoneNumber;
import com.zim.customer.infrastructure.persistence.adapteur.CustomerCodeSequenceAdapter;
import com.zim.customer.infrastructure.persistence.adapteur.CustomerRepositoryAdapter;
import com.zim.customer.infrastructure.persistence.mapper.CustomerPersistenceMapper;
import com.zim.customer.infrastructure.persistence.repository.SpringDataCustomerRepository;
import com.zim.customer.infrastructure.persistence.support.PostgresIntegrationTest;
import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Barriers put both writers past their checks, so that the database decides. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CustomerConcurrencyIT extends PostgresIntegrationTest {

  private static final int ROUNDS = 5;

  @Autowired
  SpringDataCustomerRepository springData;

  @Autowired
  JdbcTemplate jdbc;

  @Autowired
  PlatformTransactionManager transactionManager;

  private final TenantId tenant = TenantId.generate();
  private final ActorId actor = new ActorId(UUID.randomUUID());

  @Test
  void shouldLetOnlyOneOfTwoCustomersTakeAPhone() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      UUID one = existing("P" + round + "A");
      UUID two = existing("P" + round + "B");
      String phone = "+22177222000" + round;
      var racing = updater(afterPhoneCheck(new CyclicBarrier(2)));

      assertThat(together(
          () -> racing.handle(change(one, phone)),
          () -> racing.handle(change(two, phone))))
          .containsExactlyInAnyOrder("OK", "CUSTOMER_PHONE_ALREADY_EXISTS");
    }
  }

  @Test
  void shouldLetOnlyOneOfAnUpdateAndACreationTakeAPhone() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      UUID one = existing("M" + round);
      String phone = "+22177555000" + round;
      CustomerRepository racing = afterPhoneCheck(new CyclicBarrier(2));

      assertThat(together(
          () -> updater(racing).handle(change(one, phone)),
          () -> creator(racing).handle(creation(null, phone))))
          .containsExactlyInAnyOrder("OK", "CUSTOMER_PHONE_ALREADY_EXISTS");
    }
  }

  @Test
  void shouldLetOnlyOneOfTwoWritesOfTheSameCustomerSucceed() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      UUID id = existing("S" + round);
      String phone = "+22177333000" + round;
      var racing = updater(afterRead(new CyclicBarrier(2)));

      assertThat(together(
          () -> racing.handle(change(id, phone)),
          () -> racing.handle(change(id, phone))))
          .containsExactlyInAnyOrder("OK", "CONCURRENT_MODIFICATION");
    }
  }

  @Test
  void shouldLetOnlyOneOfTwoStatusChangesSucceed() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      UUID id = existing("D" + round);
      var off = new DeactivateCustomerCommand(tenant, actor, id);
      var on = new ReactivateCustomerCommand(tenant, actor, id);
      var deactivate = deactivator(afterRead(new CyclicBarrier(2)));

      assertThat(together(
          () -> deactivate.handle(off), () -> deactivate.handle(off)))
          .containsExactlyInAnyOrder("OK", "CONCURRENT_MODIFICATION");
      assertThatThrownBy(() -> in(() -> deactivator(repository()).handle(off)))
          .extracting("code").isEqualTo("CUSTOMER_ALREADY_INACTIVE");

      var reactivate = new ReactivateCustomerHandler(
          afterRead(new CyclicBarrier(2)), asked -> { }, UUID::randomUUID,
          CustomerConcurrencyIT::now, events -> { });
      assertThat(together(
          () -> reactivate.handle(on), () -> reactivate.handle(on)))
          .containsExactlyInAnyOrder("OK", "CONCURRENT_MODIFICATION");
    }
  }

  /** The first commits between the second's read and its phone check. */
  @Test
  void shouldNotMistakeItsOwnNumberForADuplicate() {
    UUID id = existing("O-1");
    var second = updater(new Adapter() {
      @Override
      public boolean existsByPhoneOnAnotherCustomer(
          TenantId owner, PhoneNumber number, CustomerId customer
      ) {
        CompletableFuture.runAsync(() -> in(() -> updater(repository())
            .handle(change(id, "+221774440000")))).join();
        return super.existsByPhoneOnAnotherCustomer(owner, number, customer);
      }
    });

    assertThatThrownBy(
        () -> in(() -> second.handle(change(id, "+221774440000"))))
        .isInstanceOf(OptimisticLockingFailureException.class);
  }

  private class Adapter extends CustomerRepositoryAdapter {
    Adapter() {
      super(springData, new CustomerPersistenceMapper());
    }
  }

  private CustomerRepository repository() {
    return new Adapter();
  }

  private CustomerRepository afterPhoneCheck(CyclicBarrier barrier) {
    return new Adapter() {
      @Override
      public boolean existsByPhone(TenantId owner, PhoneNumber number) {
        boolean taken = super.existsByPhone(owner, number);
        await(barrier);
        return taken;
      }

      @Override
      public boolean existsByPhoneOnAnotherCustomer(
          TenantId owner, PhoneNumber number, CustomerId customer
      ) {
        boolean taken =
            super.existsByPhoneOnAnotherCustomer(owner, number, customer);
        await(barrier);
        return taken;
      }
    };
  }

  private CustomerRepository afterRead(CyclicBarrier barrier) {
    return new Adapter() {
      @Override
      public Optional<Customer> findById(TenantId owner, CustomerId customer) {
        Optional<Customer> found = super.findById(owner, customer);
        await(barrier);
        return found;
      }
    };
  }

  private CreateCustomerHandler creator(CustomerRepository customers) {
    return new CreateCustomerHandler(customers, asked -> { },
        new CustomerCodeSequenceAdapter(jdbc),
        () -> new CustomerId(UUID.randomUUID()), UUID::randomUUID,
        CustomerConcurrencyIT::now, events -> { });
  }

  private UpdateCustomerHandler updater(CustomerRepository customers) {
    return new UpdateCustomerHandler(customers, asked -> { }, UUID::randomUUID,
        CustomerConcurrencyIT::now, events -> { });
  }

  private DeactivateCustomerHandler deactivator(CustomerRepository customers) {
    return new DeactivateCustomerHandler(customers, asked -> { },
        UUID::randomUUID, CustomerConcurrencyIT::now, events -> { });
  }

  private UUID existing(String code) {
    return in(() -> creator(repository()).handle(creation(code, null)))
        .customerId();
  }

  private CreateCustomerCommand creation(String code, String phone) {
    return new CreateCustomerCommand(tenant, actor, code, null, "c", phone,
        null, null, null, null, null);
  }

  private UpdateCustomerCommand change(UUID id, String phone) {
    return new UpdateCustomerCommand(tenant, actor, id, "INDIVIDUAL", "n",
        phone, null, null, null, null, null, 0);
  }

  private <T> T in(Supplier<T> work) {
    return new TransactionTemplate(transactionManager)
        .execute(status -> work.get());
  }

  private static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  private static void await(CyclicBarrier barrier) {
    try {
      barrier.await(10, TimeUnit.SECONDS);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  /** "OK" or the refusal of each of two transactions run at once. */
  private List<String> together(Supplier<?> first, Supplier<?> second)
      throws Exception {
    ExecutorService threads = Executors.newFixedThreadPool(2);
    try {
      List<Future<String>> running = new ArrayList<>();
      for (Supplier<?> work : List.of(first, second)) {
        running.add(threads.submit(() -> {
          try {
            in(work::get);
            return "OK";
          } catch (BusinessRuleViolationException refused) {
            return refused.code();
          } catch (OptimisticLockingFailureException stale) {
            return "CONCURRENT_MODIFICATION";
          }
        }));
      }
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
