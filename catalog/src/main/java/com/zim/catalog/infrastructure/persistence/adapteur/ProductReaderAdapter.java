package com.zim.catalog.infrastructure.persistence.adapteur;

import com.zim.catalog.application.port.ProductReader;
import com.zim.catalog.application.result.ProductPage;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.model.ProductStatus;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.catalog.infrastructure.persistence.entity.ProductEntity;
import com.zim.catalog.infrastructure.persistence.mapper.ProductPersistenceMapper;
import com.zim.catalog.infrastructure.persistence.repository.SpringDataProductRepository;
import com.zim.shared.domain.TenantId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Arrays;
import java.util.List;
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
  public ProductPage findPage(
      TenantId tenantId, String text, ProductStatus status, UnitOfMeasure unit,
      int page, int size
  ) {
    List<String> statuses = status == null
        ? Arrays.stream(ProductStatus.values()).map(Enum::name).toList()
        : List.of(status.name());
    List<String> units = unit == null
        ? Arrays.stream(UnitOfMeasure.values()).map(Enum::name).toList()
        : List.of(unit.name());
    Page<ProductEntity> found = text == null
        ? repository.findByTenantIdAndStatusInAndUnitIn(
            tenantId.value(), statuses, units,
            PageRequest.of(page, size, Sort.by("sku")))
        // The search query sorts itself.
        : repository.search(tenantId.value(), statuses, units, text,
            PageRequest.of(page, size));
    return new ProductPage(
        found.getContent().stream()
            .map(entity -> ProductResult.from(mapper.toDomain(entity)))
            .toList(),
        page,
        size,
        found.getTotalElements());
  }
}
