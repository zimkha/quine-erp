package com.zim.identity.testing;

import com.zim.identity.domain.model.StoreMembership;
import com.zim.identity.domain.repository.StoreMembershipRepository;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.util.ArrayList;
import java.util.List;

public final class InMemoryMemberships implements StoreMembershipRepository {

  public final List<StoreMembership> saved = new ArrayList<>();

  @Override
  public void save(StoreMembership membership) {
    saved.add(membership);
  }

  @Override
  public boolean exists(TenantId tenantId, UserId userId, StoreId storeId) {
    return findAllByUser(tenantId, userId).stream()
        .anyMatch(membership -> membership.storeId().equals(storeId));
  }

  @Override
  public List<StoreMembership> findAllByUser(TenantId tenantId, UserId userId) {
    return saved.stream()
        .filter(membership -> membership.tenantId().equals(tenantId))
        .filter(membership -> membership.userId().equals(userId))
        .toList();
  }
}
