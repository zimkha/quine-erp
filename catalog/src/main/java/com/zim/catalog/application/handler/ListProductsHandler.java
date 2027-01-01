package com.zim.catalog.application.handler;

import com.zim.catalog.application.port.ProductReader;
import com.zim.catalog.application.port.TenantActivity;
import com.zim.catalog.application.query.ListProductsQuery;
import com.zim.catalog.application.result.ProductPage;

import java.util.Objects;

public class ListProductsHandler {

  private final ProductReader products;
  private final TenantActivity tenantActivity;

  public ListProductsHandler(
      ProductReader products, TenantActivity tenantActivity
  ) {
    this.products = Objects.requireNonNull(products);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
  }

  public ProductPage handle(ListProductsQuery query) {
    tenantActivity.requireActive(query.tenantId());
    return products.findPage(query.tenantId(), query.text(), query.status(),
        query.unit(), query.page(), query.size());
  }
}
