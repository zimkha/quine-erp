package com.zim.catalog.application.port;

import java.util.List;

/** What a file holds, before any product rule is applied. */
public record ProductFile(List<Row> rows) {

  /**
   * @param number the spreadsheet row, the header being 1
   * @param wellFormed false when the row does not match the header; its
   *     cells are then empty
   */
  public record Row(
      int number,
      boolean wellFormed,
      String sku,
      String name,
      String description,
      String unit
  ) {}
}
