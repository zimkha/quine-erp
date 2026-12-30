package com.zim.organization.infrastructure.persistence.repository;

import com.zim.organization.infrastructure.persistence.entity.StoreEntity;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Read only: stores are written through their organization. */
public interface SpringDataStoreRepository extends Repository<StoreEntity, UUID> {

  List<StoreEntity> findByTenantIdAndIdIn(UUID tenantId, Collection<UUID> ids);
}
