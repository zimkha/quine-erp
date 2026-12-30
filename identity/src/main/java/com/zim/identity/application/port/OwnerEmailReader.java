package com.zim.identity.application.port;

import com.zim.shared.domain.TenantId;

import java.util.Map;
import java.util.Set;

@FunctionalInterface
public interface OwnerEmailReader {

  Map<TenantId, String> findByTenantIds(Set<TenantId> tenantIds);
}
