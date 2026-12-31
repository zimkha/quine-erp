package com.zim.catalog.presentation.rest.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code unit} stays text, so that an unknown value is a 422, not a 400. */
public record CreateProductRequest(
    @NotBlank @Size(max = 80) String sku,
    @NotBlank @Size(max = 200) String name,
    @Size(max = 2000) String description,
    @NotBlank String unit
) {}
