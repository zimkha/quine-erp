package com.zim.catalog.infrastructure.persistence;

import com.zim.catalog.application.command.CreateProductCommand;
import com.zim.catalog.application.handler.CreateProductHandler;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.valueobject.ProductId;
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

/** AC-6: two creations of one SKU at once, each in its own transaction. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ProductConcurrencyIT extends PostgresIntegrationTest {

  @Autowired
  SpringDataProductRepository springData;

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
            new ProductRepositoryAdapter(springData, new ProductPersistenceMapper()),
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

  private static void await(CyclicBarrier barrier) {
    try {
      barrier.await(10, TimeUnit.SECONDS);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }
}
