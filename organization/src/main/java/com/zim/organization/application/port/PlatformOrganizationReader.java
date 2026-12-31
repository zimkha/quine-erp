package com.zim.organization.application.port;

import java.util.Map;
import com.zim.organization.application.result.PlatformOrganizationPage;
import com.zim.shared.domain.TenantId;

import java.util.Optional;
import java.util.UUID;

/** Reads across tenants, for platform administrators only. */
public interface PlatformOrganizationReader {

  /**
   * Oldest registration first; {@code status} may be {@code null} for all, and
   * {@code query}, matched against name and legal name, {@code null} for none.
   */
  PlatformOrganizationPage find(String status, String query, int page, int size);

  /** Every status, for the same {@code query}; zero when none. */
  Map<String, Long> countsByStatus(String query);

  Optional<TenantId> tenantOf(UUID organizationId);
}
