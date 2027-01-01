package com.zim.catalog.infrastructure.persistence;

import com.zim.catalog.application.result.ProductPage;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.model.ProductStatus;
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
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductPersistenceIT extends PostgresIntegrationTest {

  @Autowired
  SpringDataProductRepository springData;

  @Autowired
  EntityManager entityManager;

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

    ProductPage first = reader.findPage(tenant, null, null, null, 0, 2);
    assertThat(first.items()).extracting(ProductResult::sku)
        .containsExactly("A-2", "A1");
    assertThat(first.totalElements()).isEqualTo(3);
    assertThat(reader.findPage(tenant, null, null, null, 5, 2).items()).isEmpty();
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
  void shouldSaveAChangeAndGiveTheNewVersion() {
    TenantId tenant = TenantId.generate();
    Product product = product(tenant, "SKU-1");
    repository().add(product);
    Product read = repository().findById(tenant, product.id()).orElseThrow();
    read.changeDetails(0, new ProductName("Fer à béton"),
        ProductDescription.ofNullable("Barre"), UnitOfMeasure.BOX,
        UUID.randomUUID(), Instant.now());

    Product saved = repository().update(read);

    assertThat(saved.version()).isEqualTo(1);
    assertThat(saved.createdAt()).isEqualTo(product.createdAt());
    assertThat(saved.sku()).isEqualTo(product.sku());
    // From the database, not from the instance the adapter changed.
    var stored = repository().findById(tenant, product.id()).orElseThrow();
    assertThat(stored.name().value()).isEqualTo("Fer à béton");
    assertThat(stored.description().value()).isEqualTo("Barre");
    assertThat(stored.unit()).isEqualTo(UnitOfMeasure.BOX);
    assertThat(stored.version()).isEqualTo(1);
    assertThat(skus(tenant, "fer a beton", null)).containsExactly("SKU-1");
    assertThatThrownBy(() -> repository().update(read))
        .isInstanceOf(OptimisticLockingFailureException.class);
  }

  @Test
  void shouldSearchWithoutCaseOrAccentsWithinTheTenant() {
    TenantId tenant = TenantId.generate();
    named(tenant, "BET-1", "Béton armé");
    named(tenant, "OEU-1", "Œillet 100%");
    named(tenant, "A_B", "Cafe\u0301 moulu");
    named(TenantId.generate(), "BET-9", "Béton");

    assertThat(skus(tenant, "beton", null)).containsExactly("BET-1");
    assertThat(skus(tenant, "BÉTON ARME", null)).containsExactly("BET-1");
    assertThat(skus(tenant, "bet-", null)).containsExactly("BET-1");
    assertThat(skus(tenant, "oeillet", null)).containsExactly("OEU-1");
    assertThat(skus(tenant, "café", null)).containsExactly("A_B");
    assertThat(skus(tenant, "%", null)).containsExactly("OEU-1");
    assertThat(skus(tenant, "_", null)).containsExactly("A_B");
    assertThat(skus(tenant, "\\", null)).isEmpty();
    assertThat(skus(tenant, "\u0301", null)).isEmpty();
    assertThat(skus(tenant, "e", ProductStatus.INACTIVE)).isEmpty();
    var page = new ProductReaderAdapter(springData, mapper)
        .findPage(tenant, "e", ProductStatus.ACTIVE, null, 1, 2);
    assertThat(page.totalElements()).isEqualTo(3);
    assertThat(page.items()).extracting(ProductResult::sku)
        .containsExactly("OEU-1");
    // A full page: only then is the count query run.
    assertThat(new ProductReaderAdapter(springData, mapper)
        .findPage(tenant, "e", ProductStatus.ACTIVE, null, 0, 1).totalElements())
        .isEqualTo(3);
  }

  @Test
  void shouldFoldLettersAndUnbreakableSpaces() {
    TenantId tenant = TenantId.generate();
    named(tenant, "A", "Straße");
    named(tenant, "B", "Ægir");
    named(tenant, "C", "Øl đo Łódź");
    named(tenant, "D", "Sac\u00a0de\u202fciment\u2007fin");

    assertThat(skus(tenant, "strasse", null)).containsExactly("A");
    assertThat(skus(tenant, "aegir", null)).containsExactly("B");
    assertThat(skus(tenant, "ol do lodz", null)).containsExactly("C");
    assertThat(skus(tenant, "sac de ciment fin", null)).containsExactly("D");
  }

  @Test
  void shouldFilterByUnitWithAndWithoutTextAndCountThem() {
    TenantId tenant = TenantId.generate();
    sold(tenant, "A", UnitOfMeasure.KG);
    sold(tenant, "B", UnitOfMeasure.BAG);
    sold(tenant, "C", UnitOfMeasure.KG);
    sold(TenantId.generate(), "D", UnitOfMeasure.LITRE);
    var reader = new ProductReaderAdapter(springData, mapper);

    for (String text : new String[] {null, "ciment"}) {
      // A full page: only then is the count query run.
      ProductPage kg = reader.findPage(tenant, text, ProductStatus.ACTIVE,
          UnitOfMeasure.KG, 0, 1);
      assertThat(kg.items()).extracting(ProductResult::sku).containsExactly("A");
      assertThat(kg.totalElements()).isEqualTo(2);
      assertThat(reader.findPage(tenant, text, ProductStatus.INACTIVE,
          UnitOfMeasure.KG, 0, 20).items()).isEmpty();
      assertThat(reader.findPage(tenant, text, null,
          UnitOfMeasure.LITRE, 0, 20).totalElements()).isZero();
    }
  }

  private void sold(TenantId tenant, String sku, UnitOfMeasure unit) {
    repository().add(Product.create(new ProductId(UUID.randomUUID()), tenant,
        new Sku(sku), new ProductName("Ciment"), null, unit,
        UUID.randomUUID(), Instant.now()));
  }

  private void named(TenantId tenant, String sku, String name) {
    repository().add(Product.create(new ProductId(UUID.randomUUID()), tenant,
        new Sku(sku), new ProductName(name), null, UnitOfMeasure.BAG,
        UUID.randomUUID(), Instant.now()));
  }

  private java.util.List<String> skus(
      TenantId tenant, String text, ProductStatus status
  ) {
    return new ProductReaderAdapter(springData, mapper)
        .findPage(tenant, text, status, null, 0, 20).items().stream()
        .map(ProductResult::sku).toList();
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
    return new ProductRepositoryAdapter(springData, mapper, entityManager);
  }

  private static Product product(TenantId tenant, String sku) {
    return Product.create(new ProductId(UUID.randomUUID()), tenant, new Sku(sku),
        new ProductName("Ciment"), ProductDescription.ofNullable("Sac"),
        UnitOfMeasure.BAG, UUID.randomUUID(),
        Instant.parse("2026-12-31T10:00:00.123456Z"));
  }
}
