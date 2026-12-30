package com.zim.quine.store;

import com.zim.identity.application.handler.FindOwnerEmailsHandler;
import com.zim.organization.application.port.OwnerContactLookup;
import com.zim.shared.domain.TenantId;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Component
class IdentityOwnerContactLookup implements OwnerContactLookup {

  private final FindOwnerEmailsHandler handler;

  IdentityOwnerContactLookup(FindOwnerEmailsHandler handler) {
    this.handler = Objects.requireNonNull(handler);
  }

  @Override
  public Map<TenantId, String> findOwnerEmails(Set<TenantId> tenantIds) {
    return handler.handle(tenantIds);
  }
}
