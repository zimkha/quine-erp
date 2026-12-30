package com.zim.identity.infrastructure.security;

import com.zim.shared.tenant.TenantNotResolvedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

final class SecurityContextPrincipal {

  private SecurityContextPrincipal() {
  }

  static AuthenticatedUser require() {
    Authentication authentication =
        SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
      throw new TenantNotResolvedException();
    }
    return user;
  }
}
