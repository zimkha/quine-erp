package com.zim.catalog.application.result;

import java.util.List;

/** {@code errorCount} counts rows, not errors. */
public record ProductImportReport(
    int totalRows,
    int createdCount,
    int skippedCount,
    int errorCount,
    List<SkippedRow> skipped,
    List<RowError> errors
) {}
