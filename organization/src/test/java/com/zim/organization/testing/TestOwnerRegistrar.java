package com.zim.organization.testing;

import com.zim.organization.application.port.OwnerContactLookup;
import com.zim.organization.application.port.OwnerRegistrar;
import com.zim.organization.application.port.OwnerRegistration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Explicit stand-in for identity's adapter in tests of the organization
 * module alone (which does not see identity). Production has no default: the
 * real adapter lives in bootstrap. Records each call, and can be told to
 * fail the next one.
 */
public final class TestOwnerRegistrar implements OwnerRegistrar {

  private final List<OwnerRegistration> calls = new CopyOnWriteArrayList<>();
  private final AtomicReference<RuntimeException> failure =
      new AtomicReference<>();

  @Override
  public void register(OwnerRegistration registration) {
    calls.add(registration);
    RuntimeException toThrow = failure.getAndSet(null);
    if (toThrow != null) {
      throw toThrow;
    }
  }

  public void failNextCallWith(RuntimeException exception) {
    failure.set(exception);
  }

  public List<OwnerRegistration> calls() {
    return List.copyOf(calls);
  }

  @TestConfiguration
  public static class Configuration {

    @Bean
    OwnerContactLookup ownerContactLookup() {
      return tenantIds -> java.util.Map.of();
    }

    @Bean
    TestOwnerRegistrar ownerRegistrar() {
      return new TestOwnerRegistrar();
    }
  }
}
