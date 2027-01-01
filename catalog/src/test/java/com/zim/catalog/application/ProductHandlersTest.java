package com.zim.catalog.application;

import com.zim.catalog.application.command.CreateProductCommand;
import com.zim.catalog.application.command.DeactivateProductCommand;
import com.zim.catalog.application.command.ReactivateProductCommand;
import com.zim.catalog.application.command.UpdateProductCommand;
import com.zim.catalog.application.exception.ProductNotFoundException;
import com.zim.catalog.application.handler.CreateProductHandler;
import com.zim.catalog.application.handler.DeactivateProductHandler;
import com.zim.catalog.application.handler.GetProductHandler;
import com.zim.catalog.application.handler.ListProductsHandler;
import com.zim.catalog.application.handler.ReactivateProductHandler;
import com.zim.catalog.application.handler.UpdateProductHandler;
import com.zim.catalog.application.query.GetProductQuery;
import com.zim.catalog.application.query.ListProductsQuery;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.event.ProductCreated;
import com.zim.catalog.domain.model.ProductStatus;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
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
  private final UpdateProductHandler update = new UpdateProductHandler(
      catalog, catalog, UUID::randomUUID, () -> NOW, catalog);
  private final DeactivateProductHandler deactivate = new DeactivateProductHandler(
      catalog, catalog, UUID::randomUUID, () -> NOW, catalog);
  private final ReactivateProductHandler reactivate = new ReactivateProductHandler(
      catalog, catalog, UUID::randomUUID, () -> NOW, catalog);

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
    refused(() -> list.handle(new ListProductsQuery(tenantA, null, null, null, 0, 20)),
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

    assertThat(list.handle(new ListProductsQuery(tenantA, null, null, null, 0, 20)).items())
        .extracting(ProductResult::sku)
        .containsExactly("A", "B");
  }

  @Test
  void shouldUpdateThenRefuseTheOldVersion() {
    UUID id = create.handle(command(tenantA, "SKU-1")).productId();

    ProductResult updated = update.handle(change(tenantA, id, "Fer", 0));

    assertThat(updated.name()).isEqualTo("Fer");
    assertThat(updated.version()).isEqualTo(1);
    assertThat(updated.sku()).isEqualTo("SKU-1");
    refused(() -> update.handle(change(tenantA, id, "Fer", 0)),
        "CONCURRENT_MODIFICATION");
    refused(() -> update.handle(change(tenantA, id, "Fer", 1)),
        "PRODUCT_ALREADY_UP_TO_DATE");
    assertThat(catalog.events).hasSize(2);
  }

  @Test
  void shouldDeactivateReactivateAndFilter() {
    UUID id = create.handle(command(tenantA, "SKU-1")).productId();
    create.handle(command(tenantA, "SKU-2"));

    assertThat(deactivate.handle(new DeactivateProductCommand(tenantA, id)).status())
        .isEqualTo("INACTIVE");
    refused(() -> deactivate.handle(new DeactivateProductCommand(tenantA, id)),
        "PRODUCT_ALREADY_INACTIVE");
    refused(() -> create.handle(command(tenantA, "SKU-1")),
        "PRODUCT_SKU_ALREADY_EXISTS");
    assertThat(list.handle(new ListProductsQuery(
        tenantA, null, ProductStatus.INACTIVE, null, 0, 20)).items())
        .extracting(ProductResult::sku).containsExactly("SKU-1");
    assertThat(list.handle(new ListProductsQuery(
        tenantA, null, null, UnitOfMeasure.KG, 0, 20)).items()).isEmpty();
    assertThat(reactivate.handle(new ReactivateProductCommand(tenantA, id)).status())
        .isEqualTo("ACTIVE");
    refused(() -> reactivate.handle(new ReactivateProductCommand(tenantA, id)),
        "PRODUCT_ALREADY_ACTIVE");
  }

  @Test
  void shouldNotChangeAnotherTenantsProductNorAnInactiveOrganizations() {
    UUID id = create.handle(command(tenantA, "SKU-1")).productId();

    for (Runnable action : new Runnable[] {
        () -> update.handle(change(tenantB, id, "x", 0)),
        () -> deactivate.handle(new DeactivateProductCommand(tenantB, id)),
        () -> reactivate.handle(new ReactivateProductCommand(tenantB, id))}) {
      assertThatThrownBy(action::run).isInstanceOf(ProductNotFoundException.class);
    }
    catalog.inactive.add(tenantA);
    refused(() -> reactivate.handle(new ReactivateProductCommand(tenantA, id)),
        "ORGANIZATION_SUSPENDED");
    refused(() -> update.handle(change(tenantA, id, " ", 0)),
        "INVALID_PRODUCT_NAME");
    refused(() -> update.handle(change(tenantA, id, "x", 9)),
        "ORGANIZATION_SUSPENDED");
    refused(() -> deactivate.handle(new DeactivateProductCommand(tenantA, id)),
        "ORGANIZATION_SUSPENDED");
    assertThat(catalog.products).singleElement()
        .extracting(product -> product.version()).isEqualTo(0L);
    assertThat(catalog.events).hasSize(1);
  }

  @Test
  void shouldRefuseBadValuesOnUpdateAfterLookingForTheProduct() {
    UUID id = create.handle(command(tenantA, "SKU-1")).productId();

    refused(() -> update.handle(new UpdateProductCommand(
        tenantA, id, "x", null, "TONNE", 0)), "INVALID_UNIT");
    refused(() -> update.handle(new UpdateProductCommand(
        tenantA, id, "x", "a".repeat(2001), "BAG", 0)),
        "INVALID_PRODUCT_DESCRIPTION");
    assertThatThrownBy(() -> update.handle(new UpdateProductCommand(
        tenantB, id, " ", null, "TONNE", 0)))
        .isInstanceOf(ProductNotFoundException.class);
  }

  @Test
  void shouldRemoveTheDescription() {
    UUID id = create.handle(new CreateProductCommand(
        tenantA, "SKU-1", "Ciment", "Sac", "BAG")).productId();

    assertThat(update.handle(change(tenantA, id, "Ciment", 0)).description())
        .isNull();
  }

  private static UpdateProductCommand change(
      TenantId tenant, UUID id, String name, long version
  ) {
    return new UpdateProductCommand(tenant, id, name, null, "BAG", version);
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
