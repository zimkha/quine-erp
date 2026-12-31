package com.zim.catalog.infrastructure.persistence.adapteur;

import com.zim.catalog.application.port.ProductReader;
import com.zim.catalog.application.result.ProductPage;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.infrastructure.persistence.entity.ProductEntity;
import com.zim.catalog.infrastructure.persistence.mapper.ProductPersistenceMapper;
import com.zim.catalog.infrastructure.persistence.repository.SpringDataProductRepository;
import com.zim.shared.domain.TenantId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Objects;

public class ProductReaderAdapter implements ProductReader {

  private final SpringDataProductRepository repository;
  private final ProductPersistenceMapper mapper;

  public ProductReaderAdapter(
      SpringDataProductRepository repository, ProductPersistenceMapper mapper
  ) {
    this.repository = Objects.requireNonNull(repository);
    this.mapper = Objects.requireNonNull(mapper);
  }

  @Override
  public ProductPage findPage(TenantId tenantId, int page, int size) {
    Page<ProductEntity> found = repository.findByTenantId(
        tenantId.value(), PageRequest.of(page, size, Sort.by("sku")));
    return new ProductPage(
        found.getContent().stream()
            .map(entity -> ProductResult.from(mapper.toDomain(entity)))
            .toList(),
        page,
        size,
        found.getTotalElements());
  }
}
