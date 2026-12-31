package com.zim.identity.presentation.rest.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateUserRequest(
    @NotBlank String email,
    @NotNull @Size(min = 12, max = 72) String password,
    @NotBlank String role,
    List<@NotNull UUID> storeIds
) {

  @Override
  public String toString() {
    return "CreateUserRequest[role=" + role + "]";
  }
}
