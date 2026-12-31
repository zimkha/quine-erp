package com.zim.identity.infrastructure.persistence.adapteur;

import com.zim.identity.domain.model.StoreMembership;
import com.zim.identity.domain.repository.StoreMembershipRepository;
import com.zim.identity.domain.rule.UserMustNotBeAttachedTwiceRule;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.identity.infrastructure.persistence.mapper.StoreMembershipPersistenceMapper;
import com.zim.identity.infrastructure.persistence.repository.SpringDataStoreMembershipRepository;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Objects;

/**
 * JPA implementation of {@link StoreMembershipRepository}. Meant to run inside
 * the caller's transaction.
 */
public final class StoreMembershipRepositoryAdapter
    implements StoreMembershipRepository {

  static final String UNIQUE_USER_STORE = "uk_store_memberships_user_store";

  private final SpringDataStoreMembershipRepository repository;
  private final StoreMembershipPersistenceMapper mapper;

  public StoreMembershipRepositoryAdapter(
      SpringDataStoreMembershipRepository repository,
      StoreMembershipPersistenceMapper mapper
  ) {
    this.repository = Objects.requireNonNull(repository);
    this.mapper = Objects.requireNonNull(mapper);
  }

  @Override
  public void save(StoreMembership membership) {
    Objects.requireNonNull(membership, "Store membership cannot be null");

    try {
      // Flush now so a unique violation surfaces here, where it can be
      // translated, rather than at commit time.
      repository.saveAndFlush(mapper.toEntity(membership));
    } catch (DataIntegrityViolationException exception) {
      if (violates(exception, UNIQUE_USER_STORE)) {
        throw new BusinessRuleViolationException(
            new UserMustNotBeAttachedTwiceRule(true)
        );
      }
      throw exception;
    }
  }

  @Override
  public boolean exists(TenantId tenantId, UserId userId, StoreId storeId) {
    return repository.existsByTenantIdAndUserIdAndStoreId(
        tenantId.value(),
        userId.value(),
        storeId.value()
    );
  }

  @Override
  public List<StoreMembership> findAllByUser(TenantId tenantId, UserId userId) {
    return repository
        .findByTenantIdAndUserId(tenantId.value(), userId.value())
        .stream()
        .map(mapper::toDomain)
        .toList();
  }

  private static boolean violates(
      DataIntegrityViolationException exception,
      String constraintName
  ) {
    for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation) {
        return constraintName.equalsIgnoreCase(violation.getConstraintName());
      }
    }
    return false;
  }
}
