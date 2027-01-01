package com.zim.catalog.application.port;

/** Reads an uploaded product file; cells are trimmed, blank rows left out. */
public interface ProductFileReader {

  int MAX_ROWS = 5000;

  /** @throws com.zim.catalog.application.exception.InvalidImportFileException */
  ProductFile read(byte[] content);
}
