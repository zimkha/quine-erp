package com.zim.organization.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import com.zim.organization.infrastructure.persistence.entity.OrganizationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SpringDataOrganizationRepository
    extends JpaRepository<OrganizationEntity, UUID> {

  @EntityGraph(attributePaths = "stores")
  Optional<OrganizationEntity> findWithStoresByIdAndTenantId(
      UUID id,
      UUID tenantId
  );

  String MATCHES = """
      (lower(o.name) like :pattern escape '\\'
       or lower(o.legalName) like :pattern escape '\\')
      """;

  @Query("select o from OrganizationEntity o where o.status in :statuses and "
      + MATCHES)
  Page<OrganizationEntity> search(
      @Param("statuses") Collection<String> statuses,
      @Param("pattern") String pattern,
      Pageable pageable
  );

  @Query("select o.status as status, count(o) as total "
      + "from OrganizationEntity o where " + MATCHES + " group by o.status")
  List<StatusCount> countByStatus(@Param("pattern") String pattern);

  interface StatusCount {

    String getStatus();

    long getTotal();
  }

  Optional<OrganizationEntity> findFirstByTenantId(UUID tenantId);

  boolean existsByNormalizedLegalNameAndStatusNot(
      String normalizedLegalName,
      String status
  );
}
