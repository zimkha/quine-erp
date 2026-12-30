package com.zim.identity.application.command;

import com.zim.shared.domain.TenantId;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record CreateUserCommand(
    TenantId tenantId,
    String email,
    String password,
    String role,
    List<UUID> storeIds
) {

  public CreateUserCommand {
    Objects.requireNonNull(tenantId, "Tenant id cannot be null");
    storeIds = storeIds == null
        ? List.of()
        : storeIds.stream().distinct().toList();
  }

  @Override
  public String toString() {
    return "CreateUserCommand[tenantId=" + tenantId + ", role=" + role + "]";
  }
}
