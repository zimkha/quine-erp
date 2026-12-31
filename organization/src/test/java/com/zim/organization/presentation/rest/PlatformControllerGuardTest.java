package com.zim.organization.presentation.rest;

import com.zim.shared.tenant.CurrentPlatformAdminProvider;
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

  @Test
  void shouldNotBeAskedWhoTheAdminIsOnTenantRoutes() {
    for (Class<?> controller : new Class<?>[] {
        OrganizationController.class,
        TenantOrganizationController.class,
        OwnOrganizationController.class
    }) {
      assertThat(Arrays.stream(controller.getDeclaredFields()))
          .noneMatch(field ->
              field.getType() == CurrentPlatformAdminProvider.class);
    }
  }
}
