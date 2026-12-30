package com.zim.identity.presentation.rest.response;

import java.util.UUID;

public record UserStatusResponse(UUID userId, boolean active) {
}
