package com.zim.catalog.application.importing;

import com.zim.catalog.application.result.ProductImportReport;
import com.zim.catalog.application.result.RowError;
import com.zim.catalog.application.result.SkippedRow;
import com.zim.catalog.domain.valueobject.ProductDescription;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;

import java.util.List;
import java.util.Set;

public record ValidatedImport(
    int totalRows, List<ProductLine> validLines, List<RowError> errors
) {

  public record ProductLine(
      int row,
      Sku sku,
      ProductName name,
      ProductDescription description,
      UnitOfMeasure unit
  ) {}

  public List<Sku> skus() {
    return validLines.stream().map(ProductLine::sku).toList();
  }

  /** The report, given the SKUs the catalog already has. */
  public ProductImportReport report(Set<Sku> existing) {
    List<SkippedRow> skipped = validLines.stream()
        .filter(line -> existing.contains(line.sku()))
        .map(line -> new SkippedRow(line.row(), line.sku().value()))
        .toList();
    int errorRows = (int) errors.stream().map(RowError::row).distinct().count();
    return new ProductImportReport(totalRows,
        validLines.size() - skipped.size(), skipped.size(), errorRows,
        skipped, errors);
  }
}
