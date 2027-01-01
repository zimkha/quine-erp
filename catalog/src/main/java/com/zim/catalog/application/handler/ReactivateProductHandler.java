package com.zim.catalog.application.handler;

import com.zim.catalog.application.command.ReactivateProductCommand;
import com.zim.catalog.application.exception.ProductNotFoundException;
import com.zim.catalog.application.port.ClockProvider;
import com.zim.catalog.application.port.DomainEventPublisher;
import com.zim.catalog.application.port.EventIdGenerator;
import com.zim.catalog.application.port.TenantActivity;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.repository.ProductRepository;
import com.zim.catalog.domain.valueobject.ProductId;

import java.util.Objects;

public class ReactivateProductHandler {

  private final ProductRepository products;
  private final TenantActivity tenantActivity;
  private final EventIdGenerator eventIds;
  private final ClockProvider clock;
  private final DomainEventPublisher events;

  public ReactivateProductHandler(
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

  public ProductResult handle(ReactivateProductCommand command) {
    Product product = products
        .findById(command.tenantId(), new ProductId(command.productId()))
        .orElseThrow(ProductNotFoundException::new);
    tenantActivity.requireActive(command.tenantId());
    product.reactivate(eventIds.generate(), clock.now());
    Product saved = products.update(product);
    events.publish(product.pullDomainEvents());
    return ProductResult.from(saved);
  }
}
