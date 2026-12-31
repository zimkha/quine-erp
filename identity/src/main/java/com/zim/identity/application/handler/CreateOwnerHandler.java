package com.zim.identity.application.handler;

import com.zim.identity.application.command.CreateOwnerCommand;
import com.zim.identity.application.port.ClockProvider;
import com.zim.identity.application.port.IdentityProviderAccounts;
import com.zim.identity.application.port.StoreMembershipIdGenerator;
import com.zim.identity.application.port.UserIdGenerator;
import com.zim.identity.application.result.CreateOwnerResult;
import com.zim.identity.domain.model.StoreMembership;
import com.zim.identity.domain.model.User;
import com.zim.identity.domain.repository.StoreMembershipRepository;
import com.zim.identity.domain.repository.UserRepository;
import com.zim.identity.domain.rule.EmailMustBeUniqueRule;
import com.zim.identity.domain.rule.TenantMustHaveSingleOwnerRule;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.PlainPassword;
import com.zim.shared.domain.BusinessRule;
import com.zim.shared.domain.BusinessRuleViolationException;

import java.time.Instant;
import java.util.Objects;

/**
 * Creates the first user of a tenant and attaches them to the headquarters.
 * Meant to run inside the caller's transaction, so that if it fails nothing
 * else registered survives, including the account at the identity provider.
 *
 * <p>The headquarters is not looked up: the caller has just created it in the
 * same transaction.
 */
public class CreateOwnerHandler {

  private final UserRepository userRepository;
  private final IdentityProviderAccounts accounts;
  private final UserIdGenerator userIdGenerator;
  private final ClockProvider clockProvider;
  private final StoreMembershipRepository membershipRepository;
  private final StoreMembershipIdGenerator membershipIdGenerator;

  public CreateOwnerHandler(
      UserRepository userRepository,
      IdentityProviderAccounts accounts,
      UserIdGenerator userIdGenerator,
      ClockProvider clockProvider,
      StoreMembershipRepository membershipRepository,
      StoreMembershipIdGenerator membershipIdGenerator
  ) {
    this.userRepository =
        Objects.requireNonNull(userRepository, "User repository cannot be null");
    this.accounts =
        Objects.requireNonNull(accounts, "Identity accounts cannot be null");
    this.userIdGenerator = Objects.requireNonNull(
        userIdGenerator,
        "User id generator cannot be null"
    );
    this.clockProvider =
        Objects.requireNonNull(clockProvider, "Clock provider cannot be null");
    this.membershipRepository = Objects.requireNonNull(
        membershipRepository,
        "Store membership repository cannot be null"
    );
    this.membershipIdGenerator = Objects.requireNonNull(
        membershipIdGenerator,
        "Store membership id generator cannot be null"
    );
  }

  public CreateOwnerResult handle(CreateOwnerCommand command) {
    Objects.requireNonNull(command, "Command cannot be null");

    Email email = new Email(command.email());
    PlainPassword password = new PlainPassword(command.password());

    check(new EmailMustBeUniqueRule(email, userRepository.existsByEmail(email)));
    check(new TenantMustHaveSingleOwnerRule(
        userRepository.existsOwnerByTenantId(command.tenantId())
    ));

    Instant createdAt = Objects.requireNonNull(
        clockProvider.now(),
        "Current time cannot be null"
    );

    // Last step that can be refused elsewhere: the account is removed by the
    // port if this unit of work does not commit.
    IdentitySubject subject = accounts.create(email, password);

    User owner = User.createOwner(
        userIdGenerator.generate(),
        command.tenantId(),
        email,
        subject,
        createdAt
    );

    userRepository.save(owner);
    membershipRepository.save(StoreMembership.attach(
        membershipIdGenerator.generate(),
        owner.id(),
        owner.tenantId(),
        command.headquartersId(),
        createdAt
    ));

    return new CreateOwnerResult(
        owner.id().value(),
        owner.tenantId().value(),
        owner.email().value(),
        owner.createdAt()
    );
  }

  private static void check(BusinessRule rule) {
    if (rule.isBroken()) {
      throw new BusinessRuleViolationException(rule);
    }
  }
}
