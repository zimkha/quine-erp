package com.zim.shared.tenant;

import java.util.UUID;

/**
 * Who is acting on a platform route. Fails closed with
 * {@link PlatformAdminNotResolvedException}.
 */
@FunctionalInterface
public interface CurrentPlatformAdminProvider {

  UUID currentAdminId();
}
