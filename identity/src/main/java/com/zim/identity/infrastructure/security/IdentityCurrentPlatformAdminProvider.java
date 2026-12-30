package com.zim.identity.infrastructure.security;

import com.zim.identity.domain.valueobject.PlatformAdminId;
import com.zim.shared.tenant.CurrentPlatformAdminProvider;
import com.zim.shared.tenant.PlatformAdminNotResolvedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

/** The principal the platform chain resolved from the database. */
public final class IdentityCurrentPlatformAdminProvider
    implements CurrentPlatformAdminProvider {

  @Override
  public UUID currentAdminId() {
    Authentication authentication =
        SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null
        && authentication.getPrincipal() instanceof PlatformAdminId id) {
      return id.value();
    }
    throw new PlatformAdminNotResolvedException();
  }
}
