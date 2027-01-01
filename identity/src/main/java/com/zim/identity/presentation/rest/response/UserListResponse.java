package com.zim.identity.presentation.rest.response;

import com.zim.identity.application.result.UserPage;

import java.util.List;
import java.util.UUID;

public record UserListResponse(
    List<Item> items, int page, int size, long totalElements
) {

  public record Item(
      UUID userId,
      String email,
      String role,
      boolean active,
      List<UUID> storeIds
  ) {
  }

  public static UserListResponse from(UserPage users) {
    return new UserListResponse(users.items().stream()
        .map(user -> new Item(
            user.userId(), user.email(), user.role(), user.active(),
            user.storeIds()))
        .toList(), users.page(), users.size(), users.totalElements());
  }
}
