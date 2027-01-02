package com.zim.supplier.application.result;

import java.util.List;

public record SupplierPage(
    List<SupplierResult> items,
    int page,
    int size,
    long totalElements
) {}
