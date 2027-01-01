package com.zim.customer.application.result;

import java.util.List;

public record CustomerPage(
    List<CustomerResult> items,
    int page,
    int size,
    long totalElements
) {}
