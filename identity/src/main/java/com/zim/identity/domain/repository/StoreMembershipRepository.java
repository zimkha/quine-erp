package com.zim.identity.domain.repository;

import com.zim.identity.domain.model.StoreMembership;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.util.List;

/** Every read is scoped by tenant. */
public interface StoreMembershipRepository {

  /**
   * Inserts a new membership. A race on the same user and store is reported
   * with the same {@code BusinessRuleViolationException} as the check made
   * before saving.
   */
  void save(StoreMembership membership);

  boolean exists(TenantId tenantId, UserId userId, StoreId storeId);

  List<StoreMembership> findAllByUser(TenantId tenantId, UserId userId);
}
