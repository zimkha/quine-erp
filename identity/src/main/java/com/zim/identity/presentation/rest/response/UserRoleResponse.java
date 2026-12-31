package com.zim.identity.presentation.rest.response;

import java.util.UUID;

public record UserRoleResponse(UUID userId, String role) {
}
