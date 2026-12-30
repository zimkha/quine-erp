package com.zim.identity.application.handler;

import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.application.port.StoreSnapshot;
import com.zim.identity.domain.repository.StoreMembershipRepository;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** The active stores a user is attached to, ordered by code. */
public class ListMyStoresHandler {

  private final StoreMembershipRepository membershipRepository;
  private final StoreDirectory storeDirectory;

  public ListMyStoresHandler(
      StoreMembershipRepository membershipRepository,
      StoreDirectory storeDirectory
  ) {
    this.membershipRepository = Objects.requireNonNull(membershipRepository);
    this.storeDirectory = Objects.requireNonNull(storeDirectory);
  }

  public List<StoreSnapshot> handle(TenantId tenantId, UserId userId) {
    List<StoreId> ids = membershipRepository.findAllByUser(tenantId, userId)
        .stream()
        .map(membership -> membership.storeId())
        .toList();
    if (ids.isEmpty()) {
      return List.of();
    }
    return storeDirectory.findAll(tenantId, ids)
        .stream()
        .filter(StoreSnapshot::active)
        .sorted(Comparator.comparing(StoreSnapshot::code))
        .toList();
  }
}
