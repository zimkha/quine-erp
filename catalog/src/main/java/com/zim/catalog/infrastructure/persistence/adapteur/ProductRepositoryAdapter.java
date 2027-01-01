package com.zim.catalog.infrastructure.persistence.adapteur;

import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.repository.ProductRepository;
import com.zim.catalog.domain.rule.ProductSkuMustBeUniqueRule;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.infrastructure.persistence.entity.ProductEntity;
import com.zim.catalog.infrastructure.persistence.mapper.ProductPersistenceMapper;
import com.zim.catalog.infrastructure.persistence.repository.SpringDataProductRepository;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class ProductRepositoryAdapter implements ProductRepository {

  private static final String UNIQUE_SKU_CONSTRAINT = "uk_products_tenant_sku";

  private static final int BATCH_SIZE = 500;

  private final SpringDataProductRepository repository;
  private final ProductPersistenceMapper mapper;
  private final EntityManager entityManager;

  public ProductRepositoryAdapter(
      SpringDataProductRepository repository, ProductPersistenceMapper mapper,
      EntityManager entityManager
  ) {
    this.entityManager = Objects.requireNonNull(entityManager);
    this.repository = Objects.requireNonNull(repository);
    this.mapper = Objects.requireNonNull(mapper);
  }

  @Override
  public void add(Product product) {
    save(() -> repository.saveAndFlush(mapper.toEntity(product)));
  }

  @Override
  public void addAll(Collection<Product> products) {
    // One flush in JDBC batches: a flush per product grows quadratically.
    entityManager.unwrap(Session.class).setJdbcBatchSize(BATCH_SIZE);
    save(() -> {
      repository.saveAll(products.stream().map(mapper::toEntity).toList());
      repository.flush();
    });
  }

  @Override
  public Set<Sku> findExistingSkus(TenantId tenantId, Collection<Sku> skus) {
    if (skus.isEmpty()) {
      return Set.of();
    }
    return repository
        .findSkus(tenantId.value(), skus.stream().map(Sku::value).toList())
        .stream()
        .map(Sku::new)
        .collect(Collectors.toSet());
  }

  private void save(Runnable write) {
    try {
      write.run();
    } catch (DataIntegrityViolationException exception) {
      // Two creations at once: the constraint is what decides.
      if (violates(exception, UNIQUE_SKU_CONSTRAINT)) {
        throw new BusinessRuleViolationException(
            new ProductSkuMustBeUniqueRule(true));
      }
      throw exception;
    }
  }

  @Override
  public Product update(Product product) {
    // The instance this transaction already loaded.
    ProductEntity entity = repository
        .findByIdAndTenantId(product.id().value(), product.tenantId().value())
        .filter(found -> found.getVersion() == product.version())
        .orElseThrow(() -> new ObjectOptimisticLockingFailureException(
            ProductEntity.class, product.id().value()));
    entity.apply(
        product.name().value(),
        product.description() == null ? null : product.description().value(),
        product.unit().name(),
        product.status().name());
    // Through the repository, so that a conflict is translated by Spring.
    repository.flush();
    return mapper.toDomain(entity);
  }

  @Override
  public Optional<Product> findById(TenantId tenantId, ProductId productId) {
    return repository
        .findByIdAndTenantId(productId.value(), tenantId.value())
        .map(mapper::toDomain);
  }

  @Override
  public boolean existsBySku(TenantId tenantId, Sku sku) {
    return repository.existsByTenantIdAndSku(tenantId.value(), sku.value());
  }

  private static boolean violates(
      DataIntegrityViolationException exception, String constraintName
  ) {
    for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation) {
        return constraintName.equalsIgnoreCase(violation.getConstraintName());
      }
    }
    return false;
  }
}
