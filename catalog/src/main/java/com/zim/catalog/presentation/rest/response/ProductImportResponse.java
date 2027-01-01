package com.zim.catalog.presentation.rest.response;

import com.zim.catalog.application.result.ProductImportReport;
import com.zim.catalog.application.result.RowError;
import com.zim.catalog.application.result.SkippedRow;

import java.util.List;

public record ProductImportResponse(
    int totalRows,
    int createdCount,
    int skippedCount,
    int errorCount,
    List<SkippedRow> skipped,
    List<RowError> errors
) {

  public static ProductImportResponse from(ProductImportReport report) {
    return new ProductImportResponse(report.totalRows(), report.createdCount(),
        report.skippedCount(), report.errorCount(), report.skipped(),
        report.errors());
  }
}
