package com.zim.identity.application.handler;

import com.zim.identity.application.port.OwnerEmailReader;
import com.zim.shared.domain.TenantId;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** For other modules (through bootstrap): the platform's review queue. */
public class FindOwnerEmailsHandler {

  private final OwnerEmailReader reader;

  public FindOwnerEmailsHandler(OwnerEmailReader reader) {
    this.reader = Objects.requireNonNull(reader);
  }

  public Map<TenantId, String> handle(Set<TenantId> tenantIds) {
    return tenantIds.isEmpty() ? Map.of() : reader.findByTenantIds(tenantIds);
  }
}
