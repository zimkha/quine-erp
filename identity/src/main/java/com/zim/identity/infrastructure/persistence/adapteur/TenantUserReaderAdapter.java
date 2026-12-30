package com.zim.identity.infrastructure.persistence.adapteur;

import com.zim.identity.application.port.TenantUserReader;
import com.zim.identity.application.result.TenantUserResult;
import com.zim.identity.infrastructure.persistence.entity.StoreMembershipEntity;
import com.zim.identity.infrastructure.persistence.repository.SpringDataStoreMembershipRepository;
import com.zim.identity.infrastructure.persistence.repository.SpringDataUserRepository;
import com.zim.shared.domain.TenantId;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/** Two queries whatever the number of users, both scoped to the tenant. */
public final class TenantUserReaderAdapter implements TenantUserReader {

  private final SpringDataUserRepository users;
  private final SpringDataStoreMembershipRepository memberships;

  public TenantUserReaderAdapter(
      SpringDataUserRepository users,
      SpringDataStoreMembershipRepository memberships
  ) {
    this.users = Objects.requireNonNull(users);
    this.memberships = Objects.requireNonNull(memberships);
  }

  @Override
  public List<TenantUserResult> findByTenant(TenantId tenantId) {
    Map<UUID, List<UUID>> stores = memberships
        .findByTenantIdOrderByAttachedAtAscIdAsc(tenantId.value())
        .stream()
        .collect(Collectors.groupingBy(
            StoreMembershipEntity::getUserId,
            Collectors.mapping(
                StoreMembershipEntity::getStoreId, Collectors.toList())));
    return users.findByTenantIdOrderByCreatedAtAscIdAsc(tenantId.value())
        .stream()
        .map(user -> new TenantUserResult(
            user.getId(),
            user.getEmail(),
            user.getRole(),
            user.isActive(),
            stores.getOrDefault(user.getId(), List.of())))
        .toList();
  }
}
