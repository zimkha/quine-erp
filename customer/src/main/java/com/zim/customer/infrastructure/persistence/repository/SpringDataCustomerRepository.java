package com.zim.customer.infrastructure.persistence.repository;

import com.zim.customer.infrastructure.persistence.entity.CustomerEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/** Only the tenant-scoped reads below may be used. */
public interface SpringDataCustomerRepository
    extends JpaRepository<CustomerEntity, UUID> {

  Optional<CustomerEntity> findByIdAndTenantId(UUID id, UUID tenantId);

  boolean existsByTenantIdAndCode(UUID tenantId, String code);

  boolean existsByTenantIdAndPhoneAndIdNot(
      UUID tenantId, String phone, UUID id);

  boolean existsByTenantIdAndPhone(UUID tenantId, String phone);

  /**
   * An empty {@code city}, {@code text} or {@code digits} means no filter: a
   * null would reach Postgres without a type. {@code strpos}: {@code %} and
   * {@code _} are ordinary characters. A text of accents only matches nothing.
   * A number is compared with {@code digits} alone. The pageable must be
   * unsorted.
   */
  @Query(value = "select c.* from customer.customers c" + SEARCH
      + " order by c.name_search, c.code",
      countQuery = "select count(*) from customer.customers c" + SEARCH,
      nativeQuery = true)
  Page<CustomerEntity> search(
      @Param("tenantId") UUID tenantId,
      @Param("statuses") Collection<String> statuses,
      @Param("types") Collection<String> types,
      @Param("city") String city,
      @Param("text") String text,
      @Param("digits") String digits,
      Pageable pageable);

  String SEARCH = " where c.tenant_id = :tenantId"
      + " and c.status in (:statuses)"
      + " and c.type in (:types)"
      + " and (:city = '' or (customer.search_key(:city) <> ''"
      + " and c.city_search = btrim(customer.search_key(:city))))"
      + " and (:text = '' or (customer.search_key(:text) <> '' and ("
      + "strpos(c.name_search, customer.search_key(:text)) > 0"
      + " or strpos(lower(c.code), customer.search_key(:text)) > 0"
      + " or strpos(c.email, customer.search_key(:text)) > 0"
      + " or (:digits <> '' and strpos(c.phone, :digits) > 0))))";
}
