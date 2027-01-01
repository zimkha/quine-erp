package com.zim.catalog.domain;

import com.zim.catalog.domain.event.ProductCreated;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.model.ProductStatus;
import com.zim.catalog.domain.rule.ProductSkuMustBeUniqueRule;
import com.zim.catalog.domain.valueobject.ProductDescription;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        new ProductName("n"), null, UnitOfMeasure.KG, ProductStatus.INACTIVE, NOW, 4);

    assertThat(product.domainEvents()).isEmpty();
  }

  @Test
  void shouldChangeItsDetailsEvenWhenInactive() {
    Product product = stored(ProductStatus.INACTIVE, "Sac");

    product.changeDetails(3, new ProductName("new"), null, UnitOfMeasure.BOX,
        UUID.randomUUID(), NOW);

    assertThat(product.name().value()).isEqualTo("new");
    assertThat(product.description()).isNull();
    assertThat(product.unit()).isEqualTo(UnitOfMeasure.BOX);
    assertThat(product.status()).isEqualTo(ProductStatus.INACTIVE);
    assertThat(product.domainEvents()).singleElement()
        .extracting("eventType").isEqualTo("catalog.product-details-updated.v1");
  }

  @Test
  void shouldCheckTheVersionBeforeLookingForAChangeAndLeaveNoTrace() {
    Product product = stored(ProductStatus.ACTIVE, null);

    refused(() -> product.changeDetails(2, new ProductName("n"), null,
        UnitOfMeasure.KG, UUID.randomUUID(), NOW), "CONCURRENT_MODIFICATION");
    refused(() -> product.changeDetails(3, new ProductName(" n "), null,
        UnitOfMeasure.KG, UUID.randomUUID(), NOW), "PRODUCT_ALREADY_UP_TO_DATE");
    refused(() -> product.reactivate(UUID.randomUUID(), NOW),
        "PRODUCT_ALREADY_ACTIVE");

    assertThat(product.name().value()).isEqualTo("n");
    assertThat(product.unit()).isEqualTo(UnitOfMeasure.KG);
    assertThat(product.status()).isEqualTo(ProductStatus.ACTIVE);
    assertThat(product.version()).isEqualTo(3);
    assertThat(product.domainEvents()).isEmpty();
  }

  @Test
  void shouldDeactivateAndReactivateOnce() {
    Product product = stored(ProductStatus.ACTIVE, null);

    product.deactivate(UUID.randomUUID(), NOW);
    refused(() -> product.deactivate(UUID.randomUUID(), NOW),
        "PRODUCT_ALREADY_INACTIVE");
    product.reactivate(UUID.randomUUID(), NOW);

    assertThat(product.status()).isEqualTo(ProductStatus.ACTIVE);
    assertThat(product.domainEvents())
        .extracting(event -> event.eventType())
        .containsExactly("catalog.product-deactivated.v1",
            "catalog.product-reactivated.v1");
  }

  private Product stored(ProductStatus status, String description) {
    return Product.reconstitute(id, tenant, new Sku("A"), new ProductName("n"),
        ProductDescription.ofNullable(description), UnitOfMeasure.KG, status,
        NOW, 3);
  }

  private static void refused(Runnable action, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code").isEqualTo(code);
  }

  @Test
  void shouldBreakTheUniquenessRuleOnlyWhenTheSkuExists() {
    assertThat(new ProductSkuMustBeUniqueRule(false).isBroken()).isFalse();
    assertThat(new ProductSkuMustBeUniqueRule(true).isBroken()).isTrue();
    assertThat(new ProductSkuMustBeUniqueRule(true).code())
        .isEqualTo("PRODUCT_SKU_ALREADY_EXISTS");
  }
}
