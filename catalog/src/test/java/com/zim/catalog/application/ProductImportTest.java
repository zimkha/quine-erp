package com.zim.catalog.application;

import com.zim.catalog.application.command.ImportProductsCommand;
import com.zim.catalog.application.exception.ImportHasInvalidRowsException;
import com.zim.catalog.application.handler.ImportProductsHandler;
import com.zim.catalog.application.handler.PreviewProductImportHandler;
import com.zim.catalog.application.importing.ProductImportValidator;
import com.zim.catalog.application.query.PreviewProductImportQuery;
import com.zim.catalog.application.result.ProductImportReport;
import com.zim.catalog.application.result.RowError;
import com.zim.catalog.application.result.SkippedRow;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.infrastructure.file.CsvProductFileReader;
import com.zim.catalog.testing.InMemoryCatalog;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductImportTest {

  private static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");
  private static final String HEADER = "sku;name;description;unit\n";

  private final InMemoryCatalog catalog = new InMemoryCatalog();
  private final TenantId tenantA = TenantId.generate();
  private final TenantId tenantB = TenantId.generate();
  private final ImportProductsHandler importer = new ImportProductsHandler(
      new CsvProductFileReader(), new ProductImportValidator(), catalog,
      catalog, () -> new ProductId(UUID.randomUUID()), UUID::randomUUID,
      () -> NOW, catalog);
  private final PreviewProductImportHandler preview =
      new PreviewProductImportHandler(new CsvProductFileReader(),
          new ProductImportValidator(), catalog, catalog);

  @Test
  void shouldCreateInSkuOrderWithOneEventEach() {
    ProductImportReport report =
        run(tenantA, "c;Ciment;;BAG\na; Fer ;HA;METRE\nb;Sable;;KG\n");

    assertThat(report).isEqualTo(
        new ProductImportReport(3, 3, 0, 0, List.of(), List.of()));
    assertThat(catalog.products)
        .extracting(product -> product.sku().value())
        .containsExactly("A", "B", "C");
    assertThat(catalog.products).allSatisfy(product -> {
      assertThat(product.status().name()).isEqualTo("ACTIVE");
      assertThat(product.createdAt()).isEqualTo(NOW);
      assertThat(product.tenantId()).isEqualTo(tenantA);
    });
    assertThat(catalog.events).hasSize(3);
  }

  @Test
  void shouldPreviewWithoutWriting() {
    run(tenantA, "a;n;;BAG\n");
    int events = catalog.events.size();

    ProductImportReport report =
        look(tenantA, "A;n;;BAG\nb;n;;BAG\nc;;;TON\n");

    assertThat(report.totalRows()).isEqualTo(3);
    assertThat(report.createdCount()).isEqualTo(1);
    assertThat(report.skipped()).containsExactly(new SkippedRow(2, "A"));
    assertThat(report.errorCount()).isEqualTo(1);
    assertThat(report.errors()).containsExactly(
        new RowError(4, "name", "VALIDATION_FAILED", "C"),
        new RowError(4, "unit", "INVALID_UNIT", "C"));
    assertThat(catalog.products).hasSize(1);
    assertThat(catalog.events).hasSize(events);
  }

  @Test
  void shouldCreateNothingAndListEveryError() {
    String longSku = "x".repeat(79) + "\uD83D\uDE00y";

    refusedRows("ok;n;;BAG\n"
        + "é;\"a\nb\";;bag\n"
        + ";" + "n".repeat(201) + ";" + "d".repeat(2001) + ";\n"
        + longSku + ";n;;BAG\n"
        + "short;n\n"
        + "d;n;\u0001x;BAG\n",
        new RowError(3, "sku", "INVALID_SKU", "é"),
        new RowError(3, "name", "INVALID_PRODUCT_NAME", "é"),
        new RowError(3, "unit", "INVALID_UNIT", "é"),
        new RowError(4, "sku", "VALIDATION_FAILED", null),
        new RowError(4, "name", "VALIDATION_FAILED", null),
        new RowError(4, "description", "VALIDATION_FAILED", null),
        new RowError(4, "unit", "VALIDATION_FAILED", null),
        new RowError(5, "sku", "VALIDATION_FAILED", "x".repeat(79)),
        new RowError(6, null, "VALIDATION_FAILED", null),
        new RowError(7, "description", "INVALID_PRODUCT_DESCRIPTION", "D"));

    assertThat(catalog.products).isEmpty();
    assertThat(catalog.events).isEmpty();
  }

  @Test
  void shouldFlagEveryOccurrenceOfADuplicateSku() {
    refusedRows("abc-1;n;;BAG\nother;n;;BAG\nABC-1 ;;;BAG\n",
        new RowError(2, "sku", "IMPORT_DUPLICATE_SKU_IN_FILE", "ABC-1"),
        new RowError(4, "sku", "IMPORT_DUPLICATE_SKU_IN_FILE", "ABC-1"),
        new RowError(4, "name", "VALIDATION_FAILED", "ABC-1"));
  }

  @Test
  void shouldNotCountDuplicatesAsProductsToCreate() {
    ProductImportReport report =
        look(tenantA, "a;n;;BAG\nb;n;;BAG\na;n;;BAG\n");

    assertThat(report.totalRows()).isEqualTo(3);
    assertThat(report.createdCount()).isEqualTo(1);
    assertThat(report.skippedCount()).isZero();
    assertThat(report.errorCount()).isEqualTo(2);
  }

  @Test
  void shouldSkipWhatTheTenantHasAndAcceptTheSameFileAgain() {
    run(tenantB, "a;n;;BAG\n");

    assertThat(run(tenantA, "a;n;;BAG\nb;n;;BAG\n").createdCount())
        .isEqualTo(2);
    ProductImportReport again = run(tenantA, "a;other;;KG\nb;n;;BAG\n");

    assertThat(again.createdCount()).isZero();
    assertThat(again.skipped())
        .containsExactly(new SkippedRow(2, "A"), new SkippedRow(3, "B"));
    assertThat(again.errors()).isEmpty();
    assertThat(catalog.products).hasSize(3);
  }

  @Test
  void shouldCheckTheRowsBeforeTheOrganizationAndWriteNothing() {
    catalog.inactive.add(tenantA);

    assertThatThrownBy(() -> run(tenantA, "a;n;;TON\n"))
        .isInstanceOf(ImportHasInvalidRowsException.class);
    for (Runnable action : new Runnable[] {
        () -> run(tenantA, "a;n;;BAG\n"), () -> look(tenantA, "a;n;;BAG\n")}) {
      assertThatThrownBy(action::run)
          .isInstanceOf(BusinessRuleViolationException.class)
          .extracting("code").isEqualTo("ORGANIZATION_SUSPENDED");
    }
    assertThat(catalog.products).isEmpty();
  }

  private ProductImportReport run(TenantId tenant, String rows) {
    return importer.handle(new ImportProductsCommand(tenant, file(rows)));
  }

  private ProductImportReport look(TenantId tenant, String rows) {
    return preview.handle(new PreviewProductImportQuery(tenant, file(rows)));
  }

  private void refusedRows(String rows, RowError... errors) {
    assertThatThrownBy(() -> run(tenantA, rows))
        .isInstanceOfSatisfying(ImportHasInvalidRowsException.class,
            exception -> assertThat(exception.errors())
                .containsExactly(errors));
  }

  private static byte[] file(String rows) {
    return (HEADER + rows).getBytes(StandardCharsets.UTF_8);
  }
}
