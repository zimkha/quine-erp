package com.zim.catalog.domain;

import com.zim.catalog.domain.event.ProductCreated;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.model.ProductStatus;
import com.zim.catalog.domain.rule.ProductSkuMustBeUniqueRule;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ProductTest {

  private static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");

  private final ProductId id = new ProductId(UUID.randomUUID());
  private final TenantId tenant = TenantId.generate();

  @Test
  void shouldBeBornActiveAndRecordItsCreation() {
    UUID eventId = UUID.randomUUID();

    Product product = Product.create(id, tenant, new Sku("A"),
        new ProductName("n"), null, UnitOfMeasure.KG, eventId, NOW);

    assertThat(product.status()).isEqualTo(ProductStatus.ACTIVE);
    assertThat(product.domainEvents()).containsExactly(new ProductCreated(
        eventId, id, tenant, new Sku("A"), UnitOfMeasure.KG, NOW));
  }

  @Test
  void shouldRecordNothingWhenReconstituted() {
    Product product = Product.reconstitute(id, tenant, new Sku("A"),
        new ProductName("n"), null, UnitOfMeasure.KG, ProductStatus.INACTIVE, NOW);

    assertThat(product.domainEvents()).isEmpty();
  }

  @Test
  void shouldBreakTheUniquenessRuleOnlyWhenTheSkuExists() {
    assertThat(new ProductSkuMustBeUniqueRule(false).isBroken()).isFalse();
    assertThat(new ProductSkuMustBeUniqueRule(true).isBroken()).isTrue();
    assertThat(new ProductSkuMustBeUniqueRule(true).code())
        .isEqualTo("PRODUCT_SKU_ALREADY_EXISTS");
  }
}
