package com.zim.catalog.infrastructure.persistence.repository;

import com.zim.catalog.infrastructure.persistence.entity.ProductEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** Only the tenant-scoped reads below may be used. */
public interface SpringDataProductRepository
    extends JpaRepository<ProductEntity, UUID> {

  Optional<ProductEntity> findByIdAndTenantId(UUID id, UUID tenantId);

  boolean existsByTenantIdAndSku(UUID tenantId, String sku);

  Page<ProductEntity> findByTenantId(UUID tenantId, Pageable pageable);
}
