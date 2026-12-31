package com.zim.catalog.application;

import com.zim.catalog.application.command.CreateProductCommand;
import com.zim.catalog.application.exception.ProductNotFoundException;
import com.zim.catalog.application.handler.CreateProductHandler;
import com.zim.catalog.application.handler.GetProductHandler;
import com.zim.catalog.application.handler.ListProductsHandler;
import com.zim.catalog.application.query.GetProductQuery;
import com.zim.catalog.application.query.ListProductsQuery;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.event.ProductCreated;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.testing.InMemoryCatalog;
import com.zim.shared.domain.DomainException;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductHandlersTest {

  private static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");

  private final InMemoryCatalog catalog = new InMemoryCatalog();
  private final TenantId tenantA = TenantId.generate();
  private final TenantId tenantB = TenantId.generate();

  private final CreateProductHandler create = new CreateProductHandler(
      catalog, catalog, () -> new ProductId(UUID.randomUUID()),
      UUID::randomUUID, () -> NOW, catalog);
  private final GetProductHandler get = new GetProductHandler(catalog, catalog);
  private final ListProductsHandler list =
      new ListProductsHandler(catalog, catalog);

  @Test
  void shouldCreateAnActiveProductAndPublishOneEvent() {
    ProductResult result = create.handle(command(tenantA, " ciment-50kg "));

    assertThat(result.sku()).isEqualTo("CIMENT-50KG");
    assertThat(result.status()).isEqualTo("ACTIVE");
    assertThat(result.description()).isNull();
    assertThat(result.createdAt()).isEqualTo(NOW);
    assertThat(catalog.events).singleElement()
        .isInstanceOf(ProductCreated.class);
  }

  @Test
  void shouldKeepTheSkuUniqueWithinATenantOnly() {
    create.handle(command(tenantA, "SKU-1"));

    refused(() -> create.handle(command(tenantA, "sku-1")),
        "PRODUCT_SKU_ALREADY_EXISTS");
    create.handle(command(tenantB, "SKU-1"));

    assertThat(catalog.products).hasSize(2);
    assertThat(catalog.events).hasSize(2);
  }

  @Test
  void shouldCheckValuesBeforeTheOrganizationStateAndTheStateBeforeTheSku() {
    create.handle(command(tenantA, "SKU-1"));
    catalog.inactive.add(tenantA);

    refused(() -> create.handle(command(tenantA, "bad sku")), "INVALID_SKU");
    refused(() -> create.handle(command(tenantA, "SKU-1")),
        "ORGANIZATION_SUSPENDED");
    refused(() -> list.handle(new ListProductsQuery(tenantA, 0, 20)),
        "ORGANIZATION_SUSPENDED");
    UUID existing = catalog.products.getFirst().id().value();
    refused(() -> get.handle(new GetProductQuery(tenantA, existing)),
        "ORGANIZATION_SUSPENDED");
    assertThat(catalog.products).hasSize(1);
    assertThat(catalog.events).hasSize(1);
  }

  @Test
  void shouldAnswerAnotherTenantsProductAsUnknown() {
    UUID id = create.handle(command(tenantA, "SKU-1")).productId();
    catalog.inactive.add(tenantB);

    // Not found comes first, even for an inactive organization.
    assertThatThrownBy(() -> get.handle(new GetProductQuery(tenantB, id)))
        .isInstanceOf(ProductNotFoundException.class)
        .hasMessage("Product not found");
    assertThat(get.handle(new GetProductQuery(tenantA, id)).sku())
        .isEqualTo("SKU-1");
  }

  @Test
  void shouldListOnlyTheTenantsProducts() {
    create.handle(command(tenantA, "B"));
    create.handle(command(tenantA, "A"));
    create.handle(command(tenantB, "C"));

    assertThat(list.handle(new ListProductsQuery(tenantA, 0, 20)).items())
        .extracting(ProductResult::sku)
        .containsExactly("A", "B");
  }

  private static CreateProductCommand command(TenantId tenant, String sku) {
    return new CreateProductCommand(tenant, sku, "Ciment", " ", "BAG");
  }

  private static void refused(Runnable action, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOf(DomainException.class)
        .extracting("code")
        .isEqualTo(code);
  }
}
