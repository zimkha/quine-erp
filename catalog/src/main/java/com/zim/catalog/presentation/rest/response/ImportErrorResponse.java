package com.zim.catalog.presentation.rest.response;

import com.zim.catalog.application.result.RowError;

import java.time.Instant;
import java.util.List;

/** The shared error body, plus the rows to correct. */
public record ImportErrorResponse(
    String code, String message, Instant timestamp, List<RowError> errors
) {}
