package com.zim.supplier.presentation.rest.response;

import com.zim.supplier.application.result.SupplierPage;

import java.util.List;

public record SupplierListResponse(
    List<SupplierResponse> items,
    int page,
    int size,
    long totalElements
) {

  public static SupplierListResponse from(SupplierPage page) {
    return new SupplierListResponse(
        page.items().stream().map(SupplierResponse::from).toList(),
        page.page(), page.size(), page.totalElements());
  }
}
