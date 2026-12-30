package com.zim.identity.application.handler;

import com.zim.identity.application.result.ResolvedSubject;
import com.zim.identity.domain.repository.StoreMembershipRepository;
import com.zim.identity.domain.repository.UserRepository;
import com.zim.identity.domain.valueobject.IdentitySubject;

import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The single source of the tenant and stores of an authenticated caller. An
 * unknown subject is empty.
 */
public class ResolveSubjectHandler {

  private final UserRepository userRepository;
  private final StoreMembershipRepository membershipRepository;

  public ResolveSubjectHandler(
      UserRepository userRepository,
      StoreMembershipRepository membershipRepository
  ) {
    this.userRepository = Objects.requireNonNull(userRepository);
    this.membershipRepository = Objects.requireNonNull(membershipRepository);
  }

  public Optional<ResolvedSubject> handle(IdentitySubject subject) {
    Objects.requireNonNull(subject, "Identity subject cannot be null");

    return userRepository.findBySubject(subject).map(user -> new ResolvedSubject(
        user.id(),
        user.tenantId(),
        user.role(),
        membershipRepository.findAllByUser(user.tenantId(), user.id())
            .stream()
            .map(membership -> membership.storeId())
            .collect(Collectors.toSet())
    ));
  }
}
