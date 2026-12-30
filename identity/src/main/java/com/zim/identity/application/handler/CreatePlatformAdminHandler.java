package com.zim.identity.application.handler;

import com.zim.identity.application.port.ClockProvider;
import com.zim.identity.domain.model.PlatformAdmin;
import com.zim.identity.domain.repository.PlatformAdminRepository;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.PlatformAdminId;

import java.util.Objects;
import java.util.UUID;

/**
 * Declares an account of the platform realm as an administrator, if it is not
 * one already. No endpoint: the operator's configuration calls it at start-up.
 */
public class CreatePlatformAdminHandler {

  private final PlatformAdminRepository repository;
  private final ClockProvider clockProvider;

  public CreatePlatformAdminHandler(
      PlatformAdminRepository repository,
      ClockProvider clockProvider
  ) {
    this.repository = Objects.requireNonNull(repository);
    this.clockProvider = Objects.requireNonNull(clockProvider);
  }

  public void handle(String subject, String email) {
    IdentitySubject identitySubject = new IdentitySubject(subject);
    if (repository.findBySubject(identitySubject).isPresent()) {
      return;
    }
    repository.save(new PlatformAdmin(
        new PlatformAdminId(UUID.randomUUID()),
        identitySubject,
        new Email(email),
        true,
        clockProvider.now()
    ));
  }
}
