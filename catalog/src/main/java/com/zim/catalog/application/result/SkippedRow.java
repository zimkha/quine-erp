package com.zim.catalog.application.result;

/** A row whose SKU the catalog already has. */
public record SkippedRow(int row, String sku) {}
