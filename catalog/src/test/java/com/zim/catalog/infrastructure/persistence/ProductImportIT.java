package com.zim.catalog.infrastructure.persistence;

import com.zim.catalog.application.command.ImportProductsCommand;
import com.zim.catalog.application.handler.ImportProductsHandler;
import com.zim.catalog.application.importing.ProductImportValidator;
import com.zim.catalog.application.result.ProductImportReport;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.catalog.infrastructure.file.CsvProductFileReader;
import com.zim.catalog.infrastructure.persistence.adapteur.ProductRepositoryAdapter;
import com.zim.catalog.infrastructure.persistence.mapper.ProductPersistenceMapper;
import com.zim.catalog.infrastructure.persistence.repository.SpringDataProductRepository;
import com.zim.catalog.infrastructure.persistence.support.PostgresIntegrationTest;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Imports in real transactions, so that a rollback is observable. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ProductImportIT extends PostgresIntegrationTest {

  @Autowired
  SpringDataProductRepository springData;

  @Autowired
  EntityManager entityManager;

  @Autowired
  PlatformTransactionManager transactionManager;

  @Autowired
  JdbcTemplate jdbc;

  @Test
  void shouldImportTheLargestAllowedFileAndThenSkipAllOfIt() {
    TenantId tenant = TenantId.generate();
    StringBuilder file = new StringBuilder("sku;name;unit\n");
    for (int i = 0; i < 5000; i++) {
      file.append("S-").append(i).append(";Produit ").append(i).append(";BAG\n");
    }

    Instant start = Instant.now();
    ProductImportReport report = importFile(tenant, file.toString());
    System.out.println("Import of 5000 rows: "
        + Duration.between(start, Instant.now()).toMillis() + " ms");

    assertThat(report.createdCount()).isEqualTo(5000);
    assertThat(count(tenant)).isEqualTo(5000);
    assertThat(importFile(tenant, file.toString()).skippedCount())
        .isEqualTo(5000);
  }

  @Test
  void shouldSkipAnInactiveProductAndKeepTenantsApart() {
    TenantId a = TenantId.generate();
    TenantId b = TenantId.generate();
    String file = "sku;name;unit\nx;n;BAG\ny;n;BAG\n";
    importFile(a, file);
    jdbc.update("UPDATE catalog.products SET status = 'INACTIVE' "
        + "WHERE tenant_id = ? AND sku = 'X'", a.value());

    assertThat(importFile(a, file).skippedCount()).isEqualTo(2);
    assertThat(importFile(b, file).createdCount()).isEqualTo(2);
    assertThat(count(a)).isEqualTo(2);
  }

  @Test
  void shouldWriteNothingWhenOneInsertOfABatchFails() {
    TenantId tenant = TenantId.generate();
    var repository = repository();
    transaction().executeWithoutResult(
        status -> repository.add(product(tenant, "S-700")));
    List<Product> batch = new ArrayList<>();
    for (int i = 0; i < 1200; i++) {
      batch.add(product(tenant, "S-" + i));
    }

    assertThatThrownBy(() -> transaction().executeWithoutResult(
        status -> repository.addAll(batch)))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code").isEqualTo("PRODUCT_SKU_ALREADY_EXISTS");
    assertThat(count(tenant)).isEqualTo(1);
  }

  private ProductImportReport importFile(TenantId tenant, String file) {
    var handler = new ImportProductsHandler(new CsvProductFileReader(),
        new ProductImportValidator(), repository(), ignored -> { },
        () -> new ProductId(UUID.randomUUID()), UUID::randomUUID, Instant::now,
        events -> { });
    return transaction().execute(status -> handler.handle(
        new ImportProductsCommand(
            tenant, file.getBytes(StandardCharsets.UTF_8))));
  }

  private TransactionTemplate transaction() {
    return new TransactionTemplate(transactionManager);
  }

  private ProductRepositoryAdapter repository() {
    return new ProductRepositoryAdapter(
        springData, new ProductPersistenceMapper(), entityManager);
  }

  private int count(TenantId tenant) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM catalog.products WHERE tenant_id = ?",
        Integer.class, tenant.value());
  }

  private static Product product(TenantId tenant, String sku) {
    return Product.create(new ProductId(UUID.randomUUID()), tenant,
        new Sku(sku), new ProductName("n"), null, UnitOfMeasure.BAG,
        UUID.randomUUID(), Instant.now());
  }
}
