package com.zim.catalog.application.port;

import com.zim.catalog.application.result.ProductPage;
import com.zim.catalog.domain.model.ProductStatus;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.shared.domain.TenantId;

/** Pages of one tenant's products, sorted by SKU. */
@FunctionalInterface
public interface ProductReader {

  ProductPage findPage(
      TenantId tenantId, String text, ProductStatus status, UnitOfMeasure unit,
      int page, int size);
}
