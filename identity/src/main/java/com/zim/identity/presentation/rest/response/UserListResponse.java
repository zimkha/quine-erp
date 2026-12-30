package com.zim.identity.presentation.rest.response;

import com.zim.identity.application.result.TenantUserResult;

import java.util.List;
import java.util.UUID;

public record UserListResponse(List<Item> items) {

  public record Item(
      UUID userId,
      String email,
      String role,
      boolean active,
      List<UUID> storeIds
  ) {
  }

  public static UserListResponse from(List<TenantUserResult> users) {
    return new UserListResponse(users.stream()
        .map(user -> new Item(
            user.userId(), user.email(), user.role(), user.active(),
            user.storeIds()))
        .toList());
  }
}
