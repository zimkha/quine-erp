package com.zim.shared.tenant;

public final class PlatformAdminNotResolvedException extends RuntimeException {

  public static final String CODE = "AUTHENTICATION_REQUIRED";

  public PlatformAdminNotResolvedException() {
    super("Authentication is required");
  }
}
