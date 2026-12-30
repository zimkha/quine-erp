package com.zim.identity.presentation.rest.request;

import jakarta.validation.constraints.NotBlank;

public record ChangeRoleRequest(@NotBlank String role) {
}
