package com.zim.quine.platform;

import com.zim.identity.application.handler.CreatePlatformAdminHandler;
import com.zim.identity.domain.repository.PlatformAdminRepository;
import com.zim.identity.domain.valueobject.IdentitySubject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Declares the first platform administrator at start-up (T9a, option 1). The
 * account is created in Keycloak by the operator; only its subject and e-mail
 * are configured here, never a password. Repeating it changes nothing.
 *
 * <p>Changing the configured account does not revoke the previous one: set
 * {@code active = false} on its row of {@code identity.platform_admins}.
 */
@Component
class PlatformAdminBootstrap implements ApplicationRunner {

  private final CreatePlatformAdminHandler createPlatformAdmin;
  private final PlatformAdminRepository admins;
  private final String subject;
  private final String email;

  PlatformAdminBootstrap(
      CreatePlatformAdminHandler createPlatformAdmin,
      PlatformAdminRepository admins,
      @Value("${quine.platform.bootstrap.subject:}") String subject,
      @Value("${quine.platform.bootstrap.email:}") String email
  ) {
    this.createPlatformAdmin = createPlatformAdmin;
    this.admins = admins;
    this.subject = subject;
    this.email = email;
  }

  @Override
  public void run(ApplicationArguments arguments) {
    if (subject.isBlank() != email.isBlank()) {
      throw new IllegalStateException(
          "Set both quine.platform.bootstrap.subject and .email, or neither");
    }
    if (!subject.isBlank()) {
      declare();
    }
  }

  private void declare() {
    try {
      createPlatformAdmin.handle(subject, email);
    } catch (DataIntegrityViolationException conflict) {
      // Another instance starting at the same time declared it first.
      if (admins.findBySubject(new IdentitySubject(subject)).isEmpty()) {
        throw new IllegalStateException(
            "The configured platform admin e-mail already belongs to another "
                + "account: update or remove its row in identity.platform_admins",
            conflict);
      }
    }
  }
}
