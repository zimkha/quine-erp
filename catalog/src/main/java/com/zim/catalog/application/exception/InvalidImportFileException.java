package com.zim.catalog.application.exception;

import com.zim.shared.domain.DomainException;

/** The file is refused as a whole. Messages never quote its content. */
public final class InvalidImportFileException extends DomainException {

  private InvalidImportFileException(String code, String message) {
    super(code, message);
  }

  public static InvalidImportFileException unreadable(String detail) {
    return new InvalidImportFileException("IMPORT_FILE_UNREADABLE",
        "The file cannot be read: " + detail);
  }

  public static InvalidImportFileException invalidHeader() {
    return new InvalidImportFileException("IMPORT_INVALID_HEADER",
        "The first row must name the columns sku, name, unit and optionally "
            + "description, each once");
  }

  public static InvalidImportFileException noRows() {
    return new InvalidImportFileException("IMPORT_NO_ROWS",
        "The file has no data row");
  }

  public static InvalidImportFileException tooManyRows(int maximum) {
    return new InvalidImportFileException("IMPORT_TOO_MANY_ROWS",
        "The file has more than " + maximum + " data rows");
  }
}
