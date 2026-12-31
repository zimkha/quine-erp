package com.zim.catalog.application.handler;

import com.zim.catalog.application.command.CreateProductCommand;
import com.zim.catalog.application.port.ClockProvider;
import com.zim.catalog.application.port.DomainEventPublisher;
import com.zim.catalog.application.port.EventIdGenerator;
import com.zim.catalog.application.port.ProductIdGenerator;
import com.zim.catalog.application.port.TenantActivity;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.repository.ProductRepository;
import com.zim.catalog.domain.rule.ProductSkuMustBeUniqueRule;
import com.zim.catalog.domain.valueobject.ProductDescription;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.shared.domain.BusinessRuleViolationException;

import java.util.Objects;

public class CreateProductHandler {

  private final ProductRepository products;
  private final TenantActivity tenantActivity;
  private final ProductIdGenerator productIds;
  private final EventIdGenerator eventIds;
  private final ClockProvider clock;
  private final DomainEventPublisher events;

  public CreateProductHandler(
      ProductRepository products,
      TenantActivity tenantActivity,
      ProductIdGenerator productIds,
      EventIdGenerator eventIds,
      ClockProvider clock,
      DomainEventPublisher events
  ) {
    this.products = Objects.requireNonNull(products);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
    this.productIds = Objects.requireNonNull(productIds);
    this.eventIds = Objects.requireNonNull(eventIds);
    this.clock = Objects.requireNonNull(clock);
    this.events = Objects.requireNonNull(events);
  }

  public ProductResult handle(CreateProductCommand command) {
    // Values first (422), then the business rules (409).
    Sku sku = new Sku(command.sku());
    ProductName name = new ProductName(command.name());
    ProductDescription description =
        ProductDescription.ofNullable(command.description());
    UnitOfMeasure unit = UnitOfMeasure.parse(command.unit());

    tenantActivity.requireActive(command.tenantId());
    var unique = new ProductSkuMustBeUniqueRule(
        products.existsBySku(command.tenantId(), sku));
    if (unique.isBroken()) {
      throw new BusinessRuleViolationException(unique);
    }

    Product product = Product.create(productIds.generate(), command.tenantId(),
        sku, name, description, unit, eventIds.generate(), clock.now());
    products.add(product);
    events.publish(product.pullDomainEvents());
    return ProductResult.from(product);
  }
}
