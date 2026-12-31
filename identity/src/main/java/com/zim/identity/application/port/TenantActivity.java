package com.zim.identity.application.port;

import com.zim.shared.domain.TenantId;

/** What identity needs to know of the tenant's organization. */
@FunctionalInterface
public interface TenantActivity {

  /**
   * Fails with a 409 {@code ORGANIZATION_<STATE>} rule violation unless the
   * organization is active.
   */
  void requireActive(TenantId tenantId);
}
