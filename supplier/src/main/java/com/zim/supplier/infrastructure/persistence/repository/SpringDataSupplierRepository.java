package com.zim.supplier.infrastructure.persistence.repository;

import com.zim.supplier.infrastructure.persistence.entity.SupplierEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/** Only the tenant-scoped reads below may be used. */
public interface SpringDataSupplierRepository
    extends JpaRepository<SupplierEntity, UUID> {

  Optional<SupplierEntity> findByIdAndTenantId(UUID id, UUID tenantId);

  boolean existsByTenantIdAndCode(UUID tenantId, String code);

  boolean existsByTenantIdAndPhone(UUID tenantId, String phone);

  /**
   * An empty {@code city}, {@code text} or {@code digits} means no filter: a
   * null would reach Postgres without a type. {@code strpos}: {@code %} and
   * {@code _} are ordinary characters. A text of accents only matches nothing.
   * A number is compared with {@code digits} alone. The pageable must be
   * unsorted.
   */
  @Query(value = "select c.* from supplier.suppliers c" + SEARCH
      + " order by c.name_search, c.code",
      countQuery = "select count(*) from supplier.suppliers c" + SEARCH,
      nativeQuery = true)
  Page<SupplierEntity> search(
      @Param("tenantId") UUID tenantId,
      @Param("statuses") Collection<String> statuses,
      @Param("city") String city,
      @Param("text") String text,
      @Param("digits") String digits,
      Pageable pageable);

  String SEARCH = " where c.tenant_id = :tenantId"
      + " and c.status in (:statuses)"
      + " and (:city = '' or (supplier.search_key(:city) <> ''"
      + " and c.city_search = btrim(supplier.search_key(:city))))"
      + " and (:text = '' or (supplier.search_key(:text) <> '' and ("
      + "strpos(c.name_search, supplier.search_key(:text)) > 0"
      + " or strpos(lower(c.code), supplier.search_key(:text)) > 0"
      + " or strpos(c.email, supplier.search_key(:text)) > 0"
      + " or (:digits <> '' and strpos(c.phone, :digits) > 0))))";
}
