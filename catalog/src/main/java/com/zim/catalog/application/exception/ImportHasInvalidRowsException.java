package com.zim.catalog.application.exception;

import com.zim.catalog.application.result.RowError;

import java.util.List;

public final class ImportHasInvalidRowsException extends RuntimeException {

  private final transient List<RowError> errors;

  public ImportHasInvalidRowsException(List<RowError> errors) {
    super("The file has invalid rows; nothing was imported");
    this.errors = List.copyOf(errors);
  }

  public String code() {
    return "IMPORT_HAS_INVALID_ROWS";
  }

  public List<RowError> errors() {
    return errors;
  }
}
