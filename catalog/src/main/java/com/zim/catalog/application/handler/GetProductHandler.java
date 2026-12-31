package com.zim.catalog.application.handler;

import com.zim.catalog.application.exception.ProductNotFoundException;
import com.zim.catalog.application.port.TenantActivity;
import com.zim.catalog.application.query.GetProductQuery;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.repository.ProductRepository;
import com.zim.catalog.domain.valueobject.ProductId;

import java.util.Objects;

public class GetProductHandler {

  private final ProductRepository products;
  private final TenantActivity tenantActivity;

  public GetProductHandler(
      ProductRepository products, TenantActivity tenantActivity
  ) {
    this.products = Objects.requireNonNull(products);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
  }

  public ProductResult handle(GetProductQuery query) {
    Product product = products
        .findById(query.tenantId(), new ProductId(query.productId()))
        .orElseThrow(ProductNotFoundException::new);
    tenantActivity.requireActive(query.tenantId());
    return ProductResult.from(product);
  }
}
