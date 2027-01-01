package com.zim.catalog.domain.repository;

import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.shared.domain.TenantId;

import java.util.Optional;

/** Every read is scoped to a tenant. */
public interface ProductRepository {

  /**
   * @throws com.zim.shared.domain.BusinessRuleViolationException
   *     {@code PRODUCT_SKU_ALREADY_EXISTS} if the tenant has this SKU
   */
  void add(Product product);

  /**
   * Saves a changed product and returns it with its new version.
   *
   * Fails as a concurrent modification if the stored product is no longer
   * the version that was read.
   */
  Product update(Product product);

  Optional<Product> findById(TenantId tenantId, ProductId productId);

  boolean existsBySku(TenantId tenantId, Sku sku);
}
