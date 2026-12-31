package com.zim.identity.application.handler;

import com.zim.identity.application.port.UserAdministration;
import com.zim.identity.domain.rule.UserMustBeActiveToBeAttachedRule;
import com.zim.identity.application.command.AttachUserToStoreCommand;
import com.zim.identity.application.exception.UserNotFoundException;
import com.zim.identity.application.port.ClockProvider;
import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.application.port.StoreMembershipIdGenerator;
import com.zim.identity.application.port.StoreSnapshot;
import com.zim.identity.application.port.TenantActivity;
import com.zim.identity.application.result.AttachUserToStoreResult;
import com.zim.identity.domain.model.StoreMembership;
import com.zim.identity.domain.repository.StoreMembershipRepository;
import com.zim.identity.domain.rule.UserMustNotBeAttachedTwiceRule;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.shared.store.StoreNotFoundException;

import java.util.Objects;

/** Attaches an existing user to an active store of the same tenant. */
public class AttachUserToStoreHandler {

  private final UserAdministration users;
  private final StoreMembershipRepository membershipRepository;
  private final StoreDirectory storeDirectory;
  private final StoreMembershipIdGenerator membershipIdGenerator;
  private final ClockProvider clockProvider;
  private final TenantActivity tenantActivity;

  public AttachUserToStoreHandler(
      UserAdministration users,
      StoreMembershipRepository membershipRepository,
      StoreDirectory storeDirectory,
      StoreMembershipIdGenerator membershipIdGenerator,
      ClockProvider clockProvider,
      TenantActivity tenantActivity
  ) {
    this.users =
        Objects.requireNonNull(users, "User repository cannot be null");
    this.membershipRepository = Objects.requireNonNull(
        membershipRepository,
        "Store membership repository cannot be null"
    );
    this.storeDirectory =
        Objects.requireNonNull(storeDirectory, "Store directory cannot be null");
    this.membershipIdGenerator = Objects.requireNonNull(
        membershipIdGenerator,
        "Store membership id generator cannot be null"
    );
    this.clockProvider =
        Objects.requireNonNull(clockProvider, "Clock provider cannot be null");
    this.tenantActivity =
        Objects.requireNonNull(tenantActivity, "Tenant activity cannot be null");
  }

  public AttachUserToStoreResult handle(AttachUserToStoreCommand command) {
    Objects.requireNonNull(command, "Command cannot be null");

    TenantId tenantId = command.tenantId();
    UserId userId = new UserId(command.userId());
    StoreId storeId = new StoreId(command.storeId());

    UserAdministration.Account account = users.find(tenantId, userId)
        .orElseThrow(UserNotFoundException::new);
    if (storeDirectory.find(tenantId, storeId)
        .filter(StoreSnapshot::active)
        .isEmpty()) {
      throw new StoreNotFoundException();
    }

    tenantActivity.requireActive(tenantId);

    UserMustBeActiveToBeAttachedRule active =
        new UserMustBeActiveToBeAttachedRule(account.active());
    if (active.isBroken()) {
      throw new BusinessRuleViolationException(active);
    }

    UserMustNotBeAttachedTwiceRule rule = new UserMustNotBeAttachedTwiceRule(
        membershipRepository.exists(tenantId, userId, storeId)
    );
    if (rule.isBroken()) {
      throw new BusinessRuleViolationException(rule);
    }

    StoreMembership membership = StoreMembership.attach(
        membershipIdGenerator.generate(),
        userId,
        tenantId,
        storeId,
        clockProvider.now()
    );
    membershipRepository.save(membership);

    return new AttachUserToStoreResult(
        userId.value(),
        storeId.value(),
        membership.attachedAt()
    );
  }
}
