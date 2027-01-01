package com.zim.catalog.infrastructure.persistence.repository;

import com.zim.catalog.infrastructure.persistence.entity.ProductEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Only the tenant-scoped reads below may be used. */
public interface SpringDataProductRepository
    extends JpaRepository<ProductEntity, UUID> {

  Optional<ProductEntity> findByIdAndTenantId(UUID id, UUID tenantId);

  boolean existsByTenantIdAndSku(UUID tenantId, String sku);

  @Query("select p.sku from ProductEntity p "
      + "where p.tenantId = :tenantId and p.sku in :skus")
  List<String> findSkus(
      @Param("tenantId") UUID tenantId, @Param("skus") Collection<String> skus);

  Page<ProductEntity> findByTenantIdAndStatusInAndUnitIn(
      UUID tenantId, Collection<String> statuses, Collection<String> units,
      Pageable pageable);

  /**
   * SKU or name containing the text, whatever case and accents. {@code strpos}:
   * {@code %} and {@code _} are ordinary characters. A text of accents only
   * matches nothing. The pageable must be unsorted.
   */
  @Query(value = "select p.* from catalog.products p" + SEARCH + " order by p.sku",
      countQuery = "select count(*) from catalog.products p" + SEARCH,
      nativeQuery = true)
  Page<ProductEntity> search(
      @Param("tenantId") UUID tenantId,
      @Param("statuses") Collection<String> statuses,
      @Param("units") Collection<String> units,
      @Param("text") String text,
      Pageable pageable);

  String SEARCH = " where p.tenant_id = :tenantId"
      + " and p.status in (:statuses)"
      + " and p.unit in (:units)"
      + " and catalog.search_key(:text) <> ''"
      + " and (strpos(lower(p.sku), catalog.search_key(:text)) > 0"
      + " or strpos(p.name_search, catalog.search_key(:text)) > 0)";
}
