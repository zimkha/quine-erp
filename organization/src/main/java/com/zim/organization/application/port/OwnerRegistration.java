package com.zim.organization.application.port;

import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;

import java.util.Objects;

/** The password is a raw string here, so it is masked in {@link #toString()}. */
public record OwnerRegistration(
    TenantId tenantId,
    StoreId headquartersId,
    String email,
    String password
) {

  public OwnerRegistration {
    Objects.requireNonNull(tenantId, "Tenant id cannot be null");
    Objects.requireNonNull(headquartersId, "Headquarters id cannot be null");
    Objects.requireNonNull(email, "E-mail cannot be null");
    Objects.requireNonNull(password, "Password cannot be null");
  }

  @Override
  public String toString() {
    return "OwnerRegistration[tenantId=" + tenantId
        + ", headquartersId=" + headquartersId
        + ", email=" + email + ", password=[PROTECTED]]";
  }
}
