package com.zim.catalog.infrastructure.persistence;

import com.zim.catalog.application.command.CreateProductCommand;
import java.util.concurrent.atomic.AtomicBoolean;
import java.nio.charset.StandardCharsets;
import com.zim.catalog.application.command.ImportProductsCommand;
import com.zim.catalog.application.handler.ImportProductsHandler;
import com.zim.catalog.application.importing.ProductImportValidator;
import com.zim.catalog.infrastructure.file.CsvProductFileReader;
import java.util.concurrent.Callable;
import jakarta.persistence.EntityManager;
import org.springframework.dao.OptimisticLockingFailureException;
import com.zim.catalog.application.command.DeactivateProductCommand;
import com.zim.catalog.application.command.UpdateProductCommand;
import com.zim.catalog.application.handler.CreateProductHandler;
import com.zim.catalog.application.handler.DeactivateProductHandler;
import com.zim.catalog.application.handler.UpdateProductHandler;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.catalog.infrastructure.persistence.adapteur.ProductRepositoryAdapter;
import com.zim.catalog.infrastructure.persistence.mapper.ProductPersistenceMapper;
import com.zim.catalog.infrastructure.persistence.repository.SpringDataProductRepository;
import com.zim.catalog.infrastructure.persistence.support.PostgresIntegrationTest;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** AC-6: two creations of one SKU at once, each in its own transaction. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ProductConcurrencyIT extends PostgresIntegrationTest {

  @Autowired
  SpringDataProductRepository springData;

  @Autowired
  EntityManager entityManager;

  @Autowired
  PlatformTransactionManager transactionManager;

  @Test
  void shouldLetExactlyOneCreationWin() throws Exception {
    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      for (int round = 0; round < 10; round++) {
        TenantId tenant = TenantId.generate();
        // Both pass the pre-check before either inserts.
        CyclicBarrier bothChecked = new CyclicBarrier(2);
        var handler = new CreateProductHandler(
            new ProductRepositoryAdapter(
                springData, new ProductPersistenceMapper(), entityManager),
            ignored -> { },
            () -> new ProductId(UUID.randomUUID()),
            () -> {
              await(bothChecked);
              return UUID.randomUUID();
            },
            Instant::now,
            events -> { });
        var command = new CreateProductCommand(tenant, "SKU-1", "n", null, "BAG");

        List<Future<Object>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
          futures.add(executor.submit(() -> {
            try {
              return new TransactionTemplate(transactionManager)
                  .execute(status -> (Object) handler.handle(command));
            } catch (RuntimeException exception) {
              return exception;
            }
          }));
        }
        List<Object> outcomes = new ArrayList<>();
        for (Future<Object> future : futures) {
          outcomes.add(future.get(30, TimeUnit.SECONDS));
        }

        assertThat(outcomes).filteredOn(ProductResult.class::isInstance).hasSize(1);
        assertThat(outcomes)
            .filteredOn(BusinessRuleViolationException.class::isInstance)
            .singleElement()
            .extracting("code")
            .isEqualTo("PRODUCT_SKU_ALREADY_EXISTS");
      }
    } finally {
      executor.shutdownNow();
    }
  }

  /** AC-7 and K2: both read the same version before either writes. */
  @Test
  void shouldLetExactlyOneConcurrentChangeWin() throws Exception {
    var repository =
        new ProductRepositoryAdapter(
            springData, new ProductPersistenceMapper(), entityManager);
    var transactions = new TransactionTemplate(transactionManager);
    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      for (int round = 0; round < 10; round++) {
        TenantId tenant = TenantId.generate();
        ProductId id = new ProductId(UUID.randomUUID());
        transactions.executeWithoutResult(status -> repository.add(Product.create(
            id, tenant, new Sku("A"), new ProductName("n"), null,
            UnitOfMeasure.BAG, UUID.randomUUID(), Instant.now())));
        CyclicBarrier bothRead = new CyclicBarrier(2);
        var update = new UpdateProductHandler(repository, ignored -> { },
            () -> {
              await(bothRead);
              return UUID.randomUUID();
            }, Instant::now, events -> { });
        var deactivate = new DeactivateProductHandler(repository, ignored -> { },
            () -> {
              await(bothRead);
              return UUID.randomUUID();
            }, Instant::now, events -> { });

        List<Callable<Object>> calls = List.of(
            () -> update.handle(new UpdateProductCommand(
                tenant, id.value(), "changed", null, "BAG", 0)),
            () -> deactivate.handle(
                new DeactivateProductCommand(tenant, id.value())));
        List<Future<Object>> futures = new ArrayList<>();
        for (Callable<Object> call : calls) {
          futures.add(executor.submit(() -> {
            try {
              return transactions.execute(status -> {
                try {
                  return call.call();
                } catch (RuntimeException exception) {
                  throw exception;
                } catch (Exception exception) {
                  throw new IllegalStateException(exception);
                }
              });
            } catch (RuntimeException exception) {
              return (Object) exception;
            }
          }));
        }
        List<Object> outcomes = new ArrayList<>();
        for (Future<Object> future : futures) {
          outcomes.add(future.get(30, TimeUnit.SECONDS));
        }

        assertThat(outcomes).filteredOn(ProductResult.class::isInstance).hasSize(1);
        assertThat(outcomes)
            .filteredOn(OptimisticLockingFailureException.class::isInstance)
            .hasSize(1);
        assertStoredIs(repository, outcomes, tenant, id);
      }
    } finally {
      executor.shutdownNow();
    }
  }

  /** AC-7: two users change the same version; only the winner's values stay. */
  @Test
  void shouldKeepTheWinnersValuesOfTwoConcurrentUpdates() throws Exception {
    var repository =
        new ProductRepositoryAdapter(
            springData, new ProductPersistenceMapper(), entityManager);
    var transactions = new TransactionTemplate(transactionManager);
    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      for (int round = 0; round < 10; round++) {
        TenantId tenant = TenantId.generate();
        ProductId id = new ProductId(UUID.randomUUID());
        transactions.executeWithoutResult(status -> repository.add(Product.create(
            id, tenant, new Sku("A"), new ProductName("n"), null,
            UnitOfMeasure.BAG, UUID.randomUUID(), Instant.now())));
        CyclicBarrier bothRead = new CyclicBarrier(2);
        var update = new UpdateProductHandler(repository, ignored -> { },
            () -> {
              await(bothRead);
              return UUID.randomUUID();
            }, Instant::now, events -> { });

        List<Future<Object>> futures = new ArrayList<>();
        for (String name : List.of("first", "second")) {
          futures.add(executor.submit(() -> {
            try {
              return transactions.execute(status -> update.handle(
                  new UpdateProductCommand(
                      tenant, id.value(), name, null, "BAG", 0)));
            } catch (RuntimeException exception) {
              return (Object) exception;
            }
          }));
        }
        List<Object> outcomes = new ArrayList<>();
        for (Future<Object> future : futures) {
          outcomes.add(future.get(30, TimeUnit.SECONDS));
        }

        assertThat(outcomes).filteredOn(ProductResult.class::isInstance).hasSize(1);
        assertThat(outcomes)
            .filteredOn(OptimisticLockingFailureException.class::isInstance)
            .hasSize(1);
        assertStoredIs(repository, outcomes, tenant, id);
      }
    } finally {
      executor.shutdownNow();
    }
  }

  /** A version read before a deactivation is stale after it. */
  @Test
  void shouldRefuseAVersionReadBeforeADeactivation() {
    var repository =
        new ProductRepositoryAdapter(
            springData, new ProductPersistenceMapper(), entityManager);
    var transactions = new TransactionTemplate(transactionManager);
    TenantId tenant = TenantId.generate();
    ProductId id = new ProductId(UUID.randomUUID());
    transactions.executeWithoutResult(status -> repository.add(Product.create(
        id, tenant, new Sku("A"), new ProductName("n"), null,
        UnitOfMeasure.BAG, UUID.randomUUID(), Instant.now())));
    var deactivate = new DeactivateProductHandler(repository, ignored -> { },
        UUID::randomUUID, Instant::now, events -> { });
    var update = new UpdateProductHandler(repository, ignored -> { },
        UUID::randomUUID, Instant::now, events -> { });
    transactions.executeWithoutResult(status -> deactivate.handle(
        new DeactivateProductCommand(tenant, id.value())));

    assertThatThrownBy(() -> transactions.executeWithoutResult(status ->
        update.handle(new UpdateProductCommand(
            tenant, id.value(), "late", null, "BAG", 0))))
        .extracting("code").isEqualTo("CONCURRENT_MODIFICATION");
    assertThat(repository.findById(tenant, id).orElseThrow().name().value())
        .isEqualTo("n");
  }

  /** AC-10: shared SKUs in opposite orders, both past the existence check. */
  @Test
  void shouldNotDeadlockTwoImportsSharingSkus() throws Exception {
    raceImports("sku;name;unit\na;n;BAG\nb;n;BAG\nc;n;BAG\n",
        "sku;name;unit\nc;n;BAG\nb;n;BAG\na;n;BAG\n");
  }

  @Test
  void shouldRefuseAnImportRacingASingleCreation() throws Exception {
    raceImports("sku;name;unit\na;n;BAG\nb;n;BAG\nc;n;BAG\n", null);
  }

  /** Without a second file, the opponent is a single creation of SKU b. */
  private void raceImports(String first, String second) throws Exception {
    var repository = new ProductRepositoryAdapter(
        springData, new ProductPersistenceMapper(), entityManager);
    var transactions = new TransactionTemplate(transactionManager);
    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      for (int round = 0; round < 10; round++) {
        TenantId tenant = TenantId.generate();
        CyclicBarrier bothChecked = new CyclicBarrier(2);
        List<Callable<Object>> calls = new ArrayList<>();
        calls.add(importing(repository, tenant, first, bothChecked));
        if (second != null) {
          calls.add(importing(repository, tenant, second, bothChecked));
        } else {
          var create = new CreateProductHandler(repository, ignored -> { },
              () -> new ProductId(UUID.randomUUID()),
              () -> {
                await(bothChecked);
                return UUID.randomUUID();
              }, Instant::now, events -> { });
          calls.add(() -> create.handle(
              new CreateProductCommand(tenant, "b", "n", null, "BAG")));
        }

        List<Future<Object>> futures = new ArrayList<>();
        for (Callable<Object> call : calls) {
          futures.add(executor.submit(() -> {
            try {
              return transactions.execute(status -> {
                try {
                  return call.call();
                } catch (RuntimeException exception) {
                  throw exception;
                } catch (Exception exception) {
                  throw new IllegalStateException(exception);
                }
              });
            } catch (RuntimeException exception) {
              return (Object) exception;
            }
          }));
        }
        List<Object> outcomes = new ArrayList<>();
        for (Future<Object> future : futures) {
          outcomes.add(future.get(30, TimeUnit.SECONDS));
        }

        assertThat(outcomes)
            .filteredOn(BusinessRuleViolationException.class::isInstance)
            .singleElement()
            .extracting("code").isEqualTo("PRODUCT_SKU_ALREADY_EXISTS");
        // The retry skips what the winner created and succeeds.
        var retry = importing(repository, tenant, first, null);
        transactions.executeWithoutResult(status -> {
          try {
            retry.call();
          } catch (Exception exception) {
            throw new IllegalStateException(exception);
          }
        });
        assertThat(repository.findExistingSkus(
            tenant, List.of(new Sku("a"), new Sku("b"), new Sku("c"))))
            .hasSize(3);
      }
    } finally {
      executor.shutdownNow();
    }
  }

  private static Callable<Object> importing(
      ProductRepositoryAdapter repository, TenantId tenant, String file,
      CyclicBarrier bothChecked
  ) {
    AtomicBoolean waited = new AtomicBoolean();
    var handler = new ImportProductsHandler(new CsvProductFileReader(),
        new ProductImportValidator(), repository, ignored -> { },
        () -> {
          // The first id is asked for after the existing SKUs were read.
          if (bothChecked != null && waited.compareAndSet(false, true)) {
            await(bothChecked);
          }
          return new ProductId(UUID.randomUUID());
        }, UUID::randomUUID, Instant::now, events -> { });
    return () -> handler.handle(new ImportProductsCommand(
        tenant, file.getBytes(StandardCharsets.UTF_8)));
  }

  /** The stored row is exactly what the winner was answered. */
  private static void assertStoredIs(
      ProductRepositoryAdapter repository, List<Object> outcomes,
      TenantId tenant, ProductId id
  ) {
    ProductResult winner = outcomes.stream()
        .filter(ProductResult.class::isInstance)
        .map(ProductResult.class::cast)
        .findFirst().orElseThrow();
    Product stored = repository.findById(tenant, id).orElseThrow();
    assertThat(stored.name().value()).isEqualTo(winner.name());
    assertThat(stored.status().name()).isEqualTo(winner.status());
    assertThat(stored.version()).isEqualTo(1);
  }

  private static void await(CyclicBarrier barrier) {
    try {
      barrier.await(10, TimeUnit.SECONDS);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }
}
