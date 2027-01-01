package com.zim.catalog.application.result;

import com.zim.catalog.domain.model.Product;

import java.time.Instant;
import java.util.UUID;

public record ProductResult(
    UUID productId,
    String sku,
    String name,
    String description,
    String unit,
    String status,
    Instant createdAt,
    long version
) {

  public static ProductResult from(Product product) {
    return new ProductResult(
        product.id().value(),
        product.sku().value(),
        product.name().value(),
        product.description() == null ? null : product.description().value(),
        product.unit().name(),
        product.status().name(),
        product.createdAt(),
        product.version());
  }
}
