package com.zim.catalog.application.importing;

import com.zim.catalog.application.importing.ValidatedImport.ProductLine;
import com.zim.catalog.application.port.ProductFile;
import com.zim.catalog.application.result.RowError;
import com.zim.catalog.domain.exception.InvalidValueException;
import com.zim.catalog.domain.valueobject.ProductDescription;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** Applies the rules of a single creation to every row, and finds all errors. */
public class ProductImportValidator {

  private static final String INVALID = "VALIDATION_FAILED";
  private static final List<String> COLUMNS =
      List.of("sku", "name", "description", "unit");

  public ValidatedImport validate(ProductFile file) {
    List<RowError> errors = new ArrayList<>();
    List<ProductLine> lines = new ArrayList<>();
    // Every row with a valid SKU counts for duplicates, whatever the rest.
    Map<Sku, List<Integer>> rowsBySku = new HashMap<>();

    for (ProductFile.Row row : file.rows()) {
      if (!row.wellFormed()) {
        errors.add(new RowError(row.number(), null, INVALID, null));
        continue;
      }
      int before = errors.size();
      Sku sku = value(row, errors, "sku", row.sku(), Sku.MAX_LENGTH, true,
          () -> new Sku(row.sku()));
      ProductName name = value(row, errors, "name", row.name(),
          ProductName.MAX_LENGTH, true, () -> new ProductName(row.name()));
      ProductDescription description = value(row, errors, "description",
          row.description(), ProductDescription.MAX_LENGTH, false,
          () -> ProductDescription.ofNullable(row.description()));
      UnitOfMeasure unit = value(row, errors, "unit", row.unit(),
          Integer.MAX_VALUE, true, () -> UnitOfMeasure.parse(row.unit()));

      if (sku != null) {
        rowsBySku.computeIfAbsent(sku, key -> new ArrayList<>())
            .add(row.number());
      }
      if (errors.size() == before) {
        lines.add(new ProductLine(row.number(), sku, name, description, unit));
      }
    }

    Set<Integer> duplicates = new HashSet<>();
    rowsBySku.forEach((sku, numbers) -> {
      if (numbers.size() > 1) {
        for (int number : numbers) {
          duplicates.add(number);
          errors.add(new RowError(number, "sku",
              "IMPORT_DUPLICATE_SKU_IN_FILE", sku.value()));
        }
      }
    });
    lines.removeIf(line -> duplicates.contains(line.row()));
    errors.sort(Comparator.comparingInt(RowError::row)
        .thenComparingInt(error -> error.column() == null
            ? COLUMNS.size() : COLUMNS.indexOf(error.column())));

    return new ValidatedImport(
        file.rows().size(), List.copyOf(lines), List.copyOf(errors));
  }

  /** Null when the cell is refused, or empty and optional. */
  private static <T> T value(
      ProductFile.Row row, List<RowError> errors, String column, String cell,
      int maxLength, boolean required, Supplier<T> factory
  ) {
    String code;
    if (required && cell.isEmpty() || cell.length() > maxLength) {
      code = INVALID;
    } else {
      try {
        return factory.get();
      } catch (InvalidValueException exception) {
        code = exception.code();
      }
    }
    errors.add(new RowError(row.number(), column, code, reported(row.sku())));
    return null;
  }

  /** The normalised SKU if it is one, else the cell, cut at 80 characters. */
  private static String reported(String cell) {
    if (cell.isEmpty()) {
      return null;
    }
    try {
      return new Sku(cell).value();
    } catch (InvalidValueException exception) {
      if (cell.length() <= Sku.MAX_LENGTH) {
        return cell;
      }
      int end = Character.isHighSurrogate(cell.charAt(Sku.MAX_LENGTH - 1))
          ? Sku.MAX_LENGTH - 1 : Sku.MAX_LENGTH;
      return cell.substring(0, end);
    }
  }
}
