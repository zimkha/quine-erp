package com.zim.identity.infrastructure.persistence.adapteur;

import com.zim.identity.application.port.TenantUserReader;
import com.zim.identity.application.query.ListUsersQuery;
import com.zim.identity.application.result.TenantUserResult;
import com.zim.identity.application.result.UserPage;
import com.zim.identity.infrastructure.persistence.entity.StoreMembershipEntity;
import com.zim.identity.infrastructure.persistence.entity.UserEntity;
import com.zim.identity.infrastructure.persistence.repository.SpringDataStoreMembershipRepository;
import com.zim.identity.infrastructure.persistence.repository.SpringDataUserRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A fixed number of queries whatever the number of users, all scoped to the
 * tenant.
 */
public final class TenantUserReaderAdapter implements TenantUserReader {

  private static final Sort OLDEST_FIRST = Sort.by("createdAt", "id");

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
  public UserPage find(ListUsersQuery query) {
    ListUsersQuery.Paging paging = query.paging();
    String key = query.text() == null ? null : SearchKey.of(query.text());
    // A text of accents only matches nothing, whereas an empty key is in all.
    if (key != null && key.isEmpty()) {
      return new UserPage(List.of(),
          paging == null ? 0 : paging.page(),
          paging == null ? 0 : paging.size(), 0);
    }
    Specification<UserEntity> matching = matching(query, key);
    if (paging == null) {
      List<UserEntity> all = users.findAll(matching, OLDEST_FIRST);
      return new UserPage(results(query, all), 0, all.size(), all.size());
    }
    Page<UserEntity> found = users.findAll(
        matching, PageRequest.of(paging.page(), paging.size(), OLDEST_FIRST));
    return new UserPage(results(query, found.getContent()),
        paging.page(), paging.size(), found.getTotalElements());
  }

  private static Specification<UserEntity> matching(
      ListUsersQuery query, String key
  ) {
    UUID tenantId = query.tenantId().value();
    return (user, criteria, cb) -> {
      List<Predicate> all = new ArrayList<>();
      all.add(cb.equal(user.get("tenantId"), tenantId));
      if (key != null) {
        // Not "like": % and _ are ordinary characters.
        all.add(cb.greaterThan(cb.locate(user.get("email"), key), 0));
      }
      if (query.role() != null) {
        all.add(cb.equal(user.get("role"), query.role().name()));
      }
      if (query.active() != null) {
        all.add(cb.equal(user.get("active"), query.active()));
      }
      if (query.storeId() != null) {
        Subquery<UUID> attached = criteria.subquery(UUID.class);
        var membership = attached.from(StoreMembershipEntity.class);
        attached.select(membership.get("id")).where(
            cb.equal(membership.get("tenantId"), tenantId),
            cb.equal(membership.get("userId"), user.get("id")),
            cb.equal(membership.get("storeId"), query.storeId().value()));
        all.add(cb.exists(attached));
      }
      return cb.and(all.toArray(Predicate[]::new));
    };
  }

  private List<TenantUserResult> results(
      ListUsersQuery query, List<UserEntity> found
  ) {
    if (found.isEmpty()) {
      return List.of();
    }
    Map<UUID, List<UUID>> stores = memberships
        .findByTenantIdAndUserIdInOrderByAttachedAtAscIdAsc(
            query.tenantId().value(),
            found.stream().map(UserEntity::getId).toList())
        .stream()
        .collect(Collectors.groupingBy(
            StoreMembershipEntity::getUserId,
            Collectors.mapping(
                StoreMembershipEntity::getStoreId, Collectors.toList())));
    return found.stream()
        .map(user -> new TenantUserResult(
            user.getId(),
            user.getEmail(),
            user.getRole(),
            user.isActive(),
            stores.getOrDefault(user.getId(), List.of())))
        .toList();
  }
}
