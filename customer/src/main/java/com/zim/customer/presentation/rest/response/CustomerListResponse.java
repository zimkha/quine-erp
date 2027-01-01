package com.zim.customer.presentation.rest.response;

import com.zim.customer.application.result.CustomerPage;

import java.util.List;

public record CustomerListResponse(
    List<CustomerResponse> items,
    int page,
    int size,
    long totalElements
) {

  public static CustomerListResponse from(CustomerPage page) {
    return new CustomerListResponse(
        page.items().stream().map(CustomerResponse::from).toList(),
        page.page(), page.size(), page.totalElements());
  }
}
