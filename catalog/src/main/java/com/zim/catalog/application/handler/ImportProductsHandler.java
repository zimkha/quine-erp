package com.zim.catalog.application.handler;

import com.zim.catalog.application.command.ImportProductsCommand;
import com.zim.catalog.application.exception.ImportHasInvalidRowsException;
import com.zim.catalog.application.importing.ProductImportValidator;
import com.zim.catalog.application.importing.ValidatedImport;
import com.zim.catalog.application.port.ClockProvider;
import com.zim.catalog.application.port.DomainEventPublisher;
import com.zim.catalog.application.port.EventIdGenerator;
import com.zim.catalog.application.port.ProductFileReader;
import com.zim.catalog.application.port.ProductIdGenerator;
import com.zim.catalog.application.port.TenantActivity;
import com.zim.catalog.application.result.ProductImportReport;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.repository.ProductRepository;
import com.zim.catalog.domain.valueobject.Sku;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** All or nothing: creates the products the catalog does not have yet. */
public class ImportProductsHandler {

  private final ProductFileReader reader;
  private final ProductImportValidator validator;
  private final ProductRepository products;
  private final TenantActivity tenantActivity;
  private final ProductIdGenerator productIds;
  private final EventIdGenerator eventIds;
  private final ClockProvider clock;
  private final DomainEventPublisher events;

  public ImportProductsHandler(
      ProductFileReader reader,
      ProductImportValidator validator,
      ProductRepository products,
      TenantActivity tenantActivity,
      ProductIdGenerator productIds,
      EventIdGenerator eventIds,
      ClockProvider clock,
      DomainEventPublisher events
  ) {
    this.reader = Objects.requireNonNull(reader);
    this.validator = Objects.requireNonNull(validator);
    this.products = Objects.requireNonNull(products);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
    this.productIds = Objects.requireNonNull(productIds);
    this.eventIds = Objects.requireNonNull(eventIds);
    this.clock = Objects.requireNonNull(clock);
    this.events = Objects.requireNonNull(events);
  }

  public ProductImportReport handle(ImportProductsCommand command) {
    ValidatedImport file = validator.validate(reader.read(command.content()));
    if (!file.errors().isEmpty()) {
      throw new ImportHasInvalidRowsException(file.errors());
    }
    tenantActivity.requireActive(command.tenantId());
    Set<Sku> existing =
        products.findExistingSkus(command.tenantId(), file.skus());

    Instant createdAt = clock.now();
    // Sorted: two imports sharing SKUs then wait for each other instead of
    // deadlocking.
    List<Product> created = file.validLines().stream()
        .filter(line -> !existing.contains(line.sku()))
        .sorted(Comparator.comparing(line -> line.sku().value()))
        .map(line -> Product.create(productIds.generate(), command.tenantId(),
            line.sku(), line.name(), line.description(), line.unit(),
            eventIds.generate(), createdAt))
        .toList();
    products.addAll(created);
    events.publish(created.stream()
        .flatMap(product -> product.pullDomainEvents().stream())
        .toList());
    return file.report(existing);
  }
}
