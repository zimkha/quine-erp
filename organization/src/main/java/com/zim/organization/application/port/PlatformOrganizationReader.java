package com.zim.organization.application.port;

import com.zim.organization.application.result.PlatformOrganizationPage;
import com.zim.shared.domain.TenantId;

import java.util.Optional;
import java.util.UUID;

/** Reads across tenants, for platform administrators only. */
public interface PlatformOrganizationReader {

  /** Oldest registration first; {@code status} may be {@code null} for all. */
  PlatformOrganizationPage find(String status, int page, int size);

  Optional<TenantId> tenantOf(UUID organizationId);
}
