package com.zim.catalog.presentation.rest.response;

import com.zim.catalog.application.result.ProductPage;

import java.util.List;

public record ProductListResponse(
    List<ProductResponse> items,
    int page,
    int size,
    long totalElements
) {

  public static ProductListResponse from(ProductPage page) {
    return new ProductListResponse(
        page.items().stream().map(ProductResponse::from).toList(),
        page.page(), page.size(), page.totalElements());
  }
}
