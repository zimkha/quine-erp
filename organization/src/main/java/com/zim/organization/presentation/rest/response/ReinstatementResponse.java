package com.zim.organization.presentation.rest.response;

import java.time.Instant;
import java.util.UUID;

public record ReinstatementResponse(UUID organizationId, String status, Instant reinstatedAt) {
}
