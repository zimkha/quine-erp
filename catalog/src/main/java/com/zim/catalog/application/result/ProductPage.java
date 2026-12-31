package com.zim.catalog.application.result;

import java.util.List;

public record ProductPage(
    List<ProductResult> items,
    int page,
    int size,
    long totalElements
) {}
