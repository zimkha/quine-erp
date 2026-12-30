package com.zim.identity.infrastructure.persistence.mapper;

import com.zim.identity.domain.model.StoreMembership;
import com.zim.identity.domain.valueobject.StoreMembershipId;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.identity.infrastructure.persistence.entity.StoreMembershipEntity;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

public final class StoreMembershipPersistenceMapper {

  public StoreMembershipEntity toEntity(StoreMembership membership) {
    return new StoreMembershipEntity(
        membership.id().value(),
        membership.userId().value(),
        membership.tenantId().value(),
        membership.storeId().value(),
        membership.attachedAt()
    );
  }

  public StoreMembership toDomain(StoreMembershipEntity entity) {
    return StoreMembership.restore(
        new StoreMembershipId(entity.getId()),
        new UserId(entity.getUserId()),
        new TenantId(entity.getTenantId()),
        new StoreId(entity.getStoreId()),
        entity.getAttachedAt()
    );
  }
}
