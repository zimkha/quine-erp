package com.zim.identity.application.handler;

import com.zim.identity.application.port.TenantUserReader;
import com.zim.identity.application.result.TenantUserResult;
import com.zim.shared.domain.TenantId;

import java.util.List;
import java.util.Objects;

public class ListUsersHandler {

  private final TenantUserReader reader;

  public ListUsersHandler(TenantUserReader reader) {
    this.reader = Objects.requireNonNull(reader);
  }

  public List<TenantUserResult> handle(TenantId tenantId) {
    Objects.requireNonNull(tenantId, "Tenant id cannot be null");
    return reader.findByTenant(tenantId);
  }
}
