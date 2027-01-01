package com.zim.catalog.application.result;

/** One thing to correct; names and descriptions are never copied here. */
public record RowError(int row, String column, String code, String sku) {}
