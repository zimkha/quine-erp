package com.zim.catalog.application.handler;

import com.zim.catalog.application.command.UpdateProductCommand;
import com.zim.catalog.application.exception.ProductNotFoundException;
import com.zim.catalog.application.port.ClockProvider;
import com.zim.catalog.application.port.DomainEventPublisher;
import com.zim.catalog.application.port.EventIdGenerator;
import com.zim.catalog.application.port.TenantActivity;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.repository.ProductRepository;
import com.zim.catalog.domain.valueobject.ProductDescription;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;

import java.util.Objects;

public class UpdateProductHandler {

  private final ProductRepository products;
  private final TenantActivity tenantActivity;
  private final EventIdGenerator eventIds;
  private final ClockProvider clock;
  private final DomainEventPublisher events;

  public UpdateProductHandler(
      ProductRepository products,
      TenantActivity tenantActivity,
      EventIdGenerator eventIds,
      ClockProvider clock,
      DomainEventPublisher events
  ) {
    this.products = Objects.requireNonNull(products);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
    this.eventIds = Objects.requireNonNull(eventIds);
    this.clock = Objects.requireNonNull(clock);
    this.events = Objects.requireNonNull(events);
  }

  public ProductResult handle(UpdateProductCommand command) {
    Product product = products
        .findById(command.tenantId(), new ProductId(command.productId()))
        .orElseThrow(ProductNotFoundException::new);
    // Values first (422), then the business rules (409).
    ProductName name = new ProductName(command.name());
    ProductDescription description =
        ProductDescription.ofNullable(command.description());
    UnitOfMeasure unit = UnitOfMeasure.parse(command.unit());
    tenantActivity.requireActive(command.tenantId());
    product.changeDetails(command.expectedVersion(), name, description, unit,
        eventIds.generate(), clock.now());
    Product saved = products.update(product);
    events.publish(product.pullDomainEvents());
    return ProductResult.from(saved);
  }
}
