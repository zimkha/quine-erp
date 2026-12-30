package com.zim.quine.platform;

import com.zim.identity.application.handler.CreatePlatformAdminHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Declares the first platform administrator at start-up (T9a, option 1). The
 * account is created in Keycloak by the operator; only its subject and e-mail
 * are configured here, never a password. Repeating it changes nothing.
 */
@Component
class PlatformAdminBootstrap implements ApplicationRunner {

  private final CreatePlatformAdminHandler createPlatformAdmin;
  private final String subject;
  private final String email;

  PlatformAdminBootstrap(
      CreatePlatformAdminHandler createPlatformAdmin,
      @Value("${quine.platform.bootstrap.subject:}") String subject,
      @Value("${quine.platform.bootstrap.email:}") String email
  ) {
    this.createPlatformAdmin = createPlatformAdmin;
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
      createPlatformAdmin.handle(subject, email);
    }
  }
}
