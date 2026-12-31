package com.zim.catalog.infrastructure.persistence;

import com.zim.catalog.application.result.ProductPage;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.valueobject.ProductDescription;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.catalog.infrastructure.persistence.adapteur.ProductReaderAdapter;
import com.zim.catalog.infrastructure.persistence.adapteur.ProductRepositoryAdapter;
import com.zim.catalog.infrastructure.persistence.mapper.ProductPersistenceMapper;
import com.zim.catalog.infrastructure.persistence.repository.SpringDataProductRepository;
import com.zim.catalog.infrastructure.persistence.support.PostgresIntegrationTest;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductPersistenceIT extends PostgresIntegrationTest {

  @Autowired
  SpringDataProductRepository springData;

  @Autowired
  JdbcTemplate jdbc;

  private final ProductPersistenceMapper mapper = new ProductPersistenceMapper();

  @Test
  void shouldReadBackOnlyWithinTheTenant() {
    TenantId tenant = TenantId.generate();
    Product product = product(tenant, "SKU-1");
    repository().add(product);

    Product found = repository().findById(tenant, product.id()).orElseThrow();
    assertThat(found.sku()).isEqualTo(product.sku());
    assertThat(found.description().value()).isEqualTo("Sac");
    assertThat(found.createdAt()).isEqualTo(product.createdAt());
    assertThat(repository().findById(TenantId.generate(), product.id()))
        .isEmpty();
    assertThat(repository().existsBySku(tenant, new Sku("sku-1"))).isTrue();
    assertThat(repository()
        .existsBySku(TenantId.generate(), new Sku("SKU-1"))).isFalse();
  }

  @Test
  void shouldSortBySkuAndPageWithinTheTenant() {
    TenantId tenant = TenantId.generate();
    for (String sku : new String[] {"B", "A-2", "A1"}) {
      repository().add(product(tenant, sku));
    }
    repository().add(product(TenantId.generate(), "A0"));
    var reader = new ProductReaderAdapter(springData, mapper);

    ProductPage first = reader.findPage(tenant, 0, 2);
    assertThat(first.items()).extracting(ProductResult::sku)
        .containsExactly("A-2", "A1");
    assertThat(first.totalElements()).isEqualTo(3);
    assertThat(reader.findPage(tenant, 5, 2).items()).isEmpty();
  }

  @Test
  void shouldMapTheUniqueConstraintToTheBusinessCode() {
    TenantId tenant = TenantId.generate();
    repository().add(product(tenant, "SKU-1"));
    repository().add(product(TenantId.generate(), "SKU-1"));

    assertThatThrownBy(() -> repository().add(product(tenant, "SKU-1")))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code")
        .isEqualTo("PRODUCT_SKU_ALREADY_EXISTS");
  }

  @Test
  void shouldRefuseInvalidRowsInTheDatabase() {
    assertRefused("lower", "n", null, "BAG", "ACTIVE");
    assertRefused("A B", "n", null, "BAG", "ACTIVE");
    assertRefused("A", " ", null, "BAG", "ACTIVE");
    assertRefused("A", "n", " ", "BAG", "ACTIVE");
    assertRefused("A", "n", null, "TONNE", "ACTIVE");
    assertRefused("A", "n", null, "BAG", "DELETED");
  }

  private void assertRefused(
      String sku, String name, String description, String unit, String status
  ) {
    // The first violation aborts the transaction: a savepoint undoes it.
    jdbc.execute("SAVEPOINT attempt");
    assertThatThrownBy(() -> jdbc.update(
        "INSERT INTO catalog.products (id, tenant_id, sku, name, description, "
            + "unit, status, created_at, version) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, now(), 0)",
        UUID.randomUUID(), UUID.randomUUID(), sku, name, description, unit, status))
        .isInstanceOf(DataIntegrityViolationException.class);
    jdbc.execute("ROLLBACK TO SAVEPOINT attempt");
  }

  private ProductRepositoryAdapter repository() {
    return new ProductRepositoryAdapter(springData, mapper);
  }

  private static Product product(TenantId tenant, String sku) {
    return Product.create(new ProductId(UUID.randomUUID()), tenant, new Sku(sku),
        new ProductName("Ciment"), ProductDescription.ofNullable("Sac"),
        UnitOfMeasure.BAG, UUID.randomUUID(),
        Instant.parse("2026-12-31T10:00:00.123456Z"));
  }
}
