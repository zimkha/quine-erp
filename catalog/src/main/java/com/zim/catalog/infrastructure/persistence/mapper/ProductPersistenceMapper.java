package com.zim.catalog.infrastructure.persistence.mapper;

import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.model.ProductStatus;
import com.zim.catalog.domain.valueobject.ProductDescription;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.catalog.infrastructure.persistence.entity.ProductEntity;
import com.zim.shared.domain.TenantId;

public class ProductPersistenceMapper {

  public ProductEntity toEntity(Product product) {
    return new ProductEntity(
        product.id().value(),
        product.tenantId().value(),
        product.sku().value(),
        product.name().value(),
        product.description() == null ? null : product.description().value(),
        product.unit().name(),
        product.status().name(),
        product.createdAt());
  }

  public Product toDomain(ProductEntity entity) {
    return Product.reconstitute(
        new ProductId(entity.getId()),
        new TenantId(entity.getTenantId()),
        new Sku(entity.getSku()),
        new ProductName(entity.getName()),
        ProductDescription.ofNullable(entity.getDescription()),
        UnitOfMeasure.parse(entity.getUnit()),
        ProductStatus.valueOf(entity.getStatus()),
        entity.getCreatedAt(),
        entity.getVersion());
  }
}
