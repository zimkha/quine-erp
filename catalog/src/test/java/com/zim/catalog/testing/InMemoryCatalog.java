package com.zim.catalog.testing;

import com.zim.catalog.application.port.DomainEventPublisher;
import com.zim.catalog.application.port.ProductReader;
import com.zim.catalog.application.port.TenantActivity;
import com.zim.catalog.application.result.ProductPage;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.model.Product;
import com.zim.catalog.domain.model.ProductStatus;
import com.zim.catalog.domain.repository.ProductRepository;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.shared.domain.BusinessRule;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.DomainEvent;
import com.zim.shared.domain.TenantId;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** The catalog's ports in memory, for handler tests. */
public class InMemoryCatalog
    implements ProductRepository, ProductReader, TenantActivity,
    DomainEventPublisher {

  public final List<Product> products = new ArrayList<>();
  public final List<DomainEvent> events = new ArrayList<>();
  public final Set<TenantId> inactive = new HashSet<>();

  @Override
  public void add(Product product) {
    products.add(product);
  }

  @Override
  public void addAll(Collection<Product> added) {
    products.addAll(added);
  }

  @Override
  public Set<Sku> findExistingSkus(TenantId tenantId, Collection<Sku> skus) {
    return skus.stream()
        .filter(sku -> existsBySku(tenantId, sku))
        .collect(Collectors.toSet());
  }

  /** A copy, as a database would give: a refused change leaves no trace. */
  @Override
  public Optional<Product> findById(TenantId tenantId, ProductId productId) {
    return products.stream()
        .filter(p -> p.tenantId().equals(tenantId) && p.id().equals(productId))
        .map(p -> copy(p, p.version()))
        .findFirst();
  }

  @Override
  public Product update(Product product) {
    for (int i = 0; i < products.size(); i++) {
      if (products.get(i).id().equals(product.id())) {
        products.set(i, copy(product, product.version() + 1));
        return copy(products.get(i), products.get(i).version());
      }
    }
    throw new IllegalStateException("Unknown product");
  }

  private static Product copy(Product p, long version) {
    return Product.reconstitute(p.id(), p.tenantId(), p.sku(), p.name(),
        p.description(), p.unit(), p.status(), p.createdAt(), version);
  }

  @Override
  public boolean existsBySku(TenantId tenantId, Sku sku) {
    return products.stream()
        .anyMatch(p -> p.tenantId().equals(tenantId) && p.sku().equals(sku));
  }

  /** Plain containment: accent folding belongs to the database. */
  @Override
  public ProductPage findPage(
      TenantId tenantId, String text, ProductStatus status, UnitOfMeasure unit,
      int page, int size
  ) {
    List<ProductResult> all = products.stream()
        .filter(p -> p.tenantId().equals(tenantId))
        .filter(p -> status == null || p.status() == status)
        .filter(p -> unit == null || p.unit() == unit)
        .filter(p -> text == null || p.sku().value().contains(text)
            || p.name().value().contains(text))
        .sorted(Comparator.comparing(p -> p.sku().value()))
        .map(ProductResult::from)
        .toList();
    return new ProductPage(
        all.stream().skip((long) page * size).limit(size).toList(),
        page, size, all.size());
  }

  @Override
  public void requireActive(TenantId tenantId) {
    if (inactive.contains(tenantId)) {
      throw new BusinessRuleViolationException(new BusinessRule() {
        @Override
        public boolean isBroken() {
          return true;
        }

        @Override
        public String code() {
          return "ORGANIZATION_SUSPENDED";
        }

        @Override
        public String message() {
          return "The organization is not active";
        }
      });
    }
  }

  @Override
  public void publish(Collection<DomainEvent> domainEvents) {
    events.addAll(domainEvents);
  }
}
