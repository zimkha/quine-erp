package com.zim.identity.application.handler;

import com.zim.identity.application.command.CreateUserCommand;
import com.zim.identity.application.port.ClockProvider;
import com.zim.identity.application.port.IdentityProviderAccounts;
import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.application.port.StoreMembershipIdGenerator;
import com.zim.identity.application.port.StoreSnapshot;
import com.zim.identity.application.port.TenantActivity;
import com.zim.identity.application.port.UserIdGenerator;
import com.zim.identity.application.result.CreateUserResult;
import com.zim.identity.domain.model.StoreMembership;
import com.zim.identity.domain.model.User;
import com.zim.identity.domain.repository.StoreMembershipRepository;
import com.zim.identity.domain.repository.UserRepository;
import com.zim.identity.domain.rule.EmailMustBeUniqueRule;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.PlainPassword;
import com.zim.identity.domain.valueobject.Role;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.shared.store.StoreNotFoundException;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * The owner adds a user to their tenant, with the stores they work in. Must run
 * in one transaction: nothing survives a failure, the account included.
 */
public class CreateUserHandler {

  private final UserRepository userRepository;
  private final IdentityProviderAccounts accounts;
  private final UserIdGenerator userIdGenerator;
  private final ClockProvider clockProvider;
  private final StoreMembershipRepository membershipRepository;
  private final StoreMembershipIdGenerator membershipIdGenerator;
  private final StoreDirectory storeDirectory;
  private final TenantActivity tenantActivity;

  public CreateUserHandler(
      UserRepository userRepository,
      IdentityProviderAccounts accounts,
      UserIdGenerator userIdGenerator,
      ClockProvider clockProvider,
      StoreMembershipRepository membershipRepository,
      StoreMembershipIdGenerator membershipIdGenerator,
      StoreDirectory storeDirectory,
      TenantActivity tenantActivity
  ) {
    this.userRepository = Objects.requireNonNull(userRepository);
    this.accounts = Objects.requireNonNull(accounts);
    this.userIdGenerator = Objects.requireNonNull(userIdGenerator);
    this.clockProvider = Objects.requireNonNull(clockProvider);
    this.membershipRepository = Objects.requireNonNull(membershipRepository);
    this.membershipIdGenerator = Objects.requireNonNull(membershipIdGenerator);
    this.storeDirectory = Objects.requireNonNull(storeDirectory);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
  }

  public CreateUserResult handle(CreateUserCommand command) {
    Objects.requireNonNull(command, "Command cannot be null");

    TenantId tenantId = command.tenantId();
    List<StoreId> storeIds = command.storeIds().stream().map(StoreId::new).toList();

    long usable = storeIds.isEmpty() ? 0 : storeDirectory
        .findAll(tenantId, storeIds)
        .stream()
        .filter(StoreSnapshot::active)
        .count();
    if (usable != storeIds.size()) {
      throw new StoreNotFoundException();
    }

    Email email = new Email(command.email());
    PlainPassword password = new PlainPassword(command.password());
    Role role = Role.parseAssignable(command.role());

    // Before anything reaches the identity provider.
    tenantActivity.requireActive(tenantId);

    EmailMustBeUniqueRule unique =
        new EmailMustBeUniqueRule(email, userRepository.existsByEmail(email));
    if (unique.isBroken()) {
      throw new BusinessRuleViolationException(unique);
    }

    Instant now = clockProvider.now();
    IdentitySubject subject = accounts.create(email, password);
    User user = User.createMember(
        userIdGenerator.generate(), tenantId, email, subject, role, now);
    userRepository.save(user);
    for (StoreId storeId : storeIds) {
      membershipRepository.save(StoreMembership.attach(
          membershipIdGenerator.generate(), user.id(), tenantId, storeId, now));
    }

    return new CreateUserResult(
        user.id().value(),
        email.value(),
        role.name(),
        command.storeIds(),
        now
    );
  }
}
