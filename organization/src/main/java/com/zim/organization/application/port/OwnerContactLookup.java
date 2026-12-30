package com.zim.organization.application.port;

import com.zim.shared.domain.TenantId;

import java.util.Map;
import java.util.Set;

@FunctionalInterface
public interface OwnerContactLookup {

  /** Owner e-mail per tenant; a tenant without an owner is absent. */
  Map<TenantId, String> findOwnerEmails(Set<TenantId> tenantIds);
}
