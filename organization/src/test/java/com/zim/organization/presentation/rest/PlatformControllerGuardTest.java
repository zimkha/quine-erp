package com.zim.organization.presentation.rest;

import com.zim.shared.tenant.CurrentTenantProvider;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/** A platform route has no tenant: its controller must not ask for one. */
class PlatformControllerGuardTest {

  @Test
  void shouldNotDependOnTheCurrentTenant() {
    assertThat(Arrays.stream(
        PlatformOrganizationController.class.getDeclaredFields()))
        .noneMatch(field -> field.getType() == CurrentTenantProvider.class);
  }
}
