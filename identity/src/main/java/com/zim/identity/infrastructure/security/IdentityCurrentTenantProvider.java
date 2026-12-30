package com.zim.identity.infrastructure.security;

import com.zim.shared.domain.TenantId;
import com.zim.shared.tenant.CurrentTenantProvider;

public final class IdentityCurrentTenantProvider
    implements CurrentTenantProvider {

  @Override
  public TenantId currentTenant() {
    return SecurityContextPrincipal.require().tenantId();
  }
}
