package com.zim.identity.infrastructure.persistence.repository;

import com.zim.identity.infrastructure.persistence.entity.StoreMembershipEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SpringDataStoreMembershipRepository
    extends JpaRepository<StoreMembershipEntity, UUID> {

  boolean existsByTenantIdAndUserIdAndStoreId(
      UUID tenantId,
      UUID userId,
      UUID storeId
  );

  List<StoreMembershipEntity> findByTenantIdAndUserIdInOrderByAttachedAtAscIdAsc(
      UUID tenantId, Collection<UUID> userIds);

  List<StoreMembershipEntity> findByTenantIdAndUserId(UUID tenantId, UUID userId);
}
