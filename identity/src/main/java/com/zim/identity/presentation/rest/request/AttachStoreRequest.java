package com.zim.identity.presentation.rest.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AttachStoreRequest(@NotNull UUID storeId) {
}
