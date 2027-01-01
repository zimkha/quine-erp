package com.zim.catalog.domain.repository;

import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.shared.domain.TenantId;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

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

  /** Adds many new products at once; same failure as {@link #add}. */
  void addAll(Collection<Product> products);

  /** Those of the SKUs the tenant already has, whatever their status. */
  Set<Sku> findExistingSkus(TenantId tenantId, Collection<Sku> skus);

  Optional<Product> findById(TenantId tenantId, ProductId productId);

  boolean existsBySku(TenantId tenantId, Sku sku);
}
