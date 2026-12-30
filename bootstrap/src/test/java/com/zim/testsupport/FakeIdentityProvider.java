package com.zim.testsupport;

import com.zim.identity.application.port.IdentityProviderAccounts;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.PlainPassword;
import com.zim.shared.error.DependencyUnavailableException;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** In-memory identity provider for ITs that are not about Keycloak. */
public final class FakeIdentityProvider implements IdentityProviderAccounts {

  private final AtomicBoolean unavailable = new AtomicBoolean();

  public void failNextCreation() {
    unavailable.set(true);
  }

  @Override
  public IdentitySubject create(Email email, PlainPassword password) {
    if (unavailable.getAndSet(false)) {
      throw new DependencyUnavailableException(
          "IDENTITY_PROVIDER_UNAVAILABLE",
          "The identity provider is unavailable");
    }
    return new IdentitySubject(UUID.randomUUID().toString());
  }

  @Override
  public void delete(IdentitySubject subject) {
    // Compensation belongs to the Keycloak adapter.
  }

  @TestConfiguration(proxyBeanMethods = false)
  public static class Configuration {

    @Bean
    @Primary
    FakeIdentityProvider fakeIdentityProvider() {
      return new FakeIdentityProvider();
    }
  }
}
