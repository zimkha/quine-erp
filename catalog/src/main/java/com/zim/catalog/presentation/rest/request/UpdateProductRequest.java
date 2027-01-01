package com.zim.catalog.presentation.rest.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Replaces the three values; {@code version} is the one the caller read. */
public record UpdateProductRequest(
    @NotBlank @Size(max = 200) String name,
    @Size(max = 2000) String description,
    @NotBlank String unit,
    @NotNull Long version
) {}
