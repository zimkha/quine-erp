package com.zim.catalog.presentation.rest.response;

import com.zim.catalog.application.result.ProductResult;

import java.time.Instant;
import java.util.UUID;

public record ProductResponse(
    UUID productId,
    String sku,
    String name,
    String description,
    String unit,
    String status,
    Instant createdAt,
    long version
) {

  public static ProductResponse from(ProductResult result) {
    return new ProductResponse(result.productId(), result.sku(), result.name(),
        result.description(), result.unit(), result.status(), result.createdAt(),
        result.version());
  }
}
