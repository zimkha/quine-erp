package com.zim.customer.application.query;

import com.zim.customer.domain.model.CustomerStatus;
import com.zim.customer.domain.model.CustomerType;
import com.zim.shared.domain.TenantId;

/** Every filter is null when not asked for. */
public record ListCustomersQuery(
    TenantId tenantId,
    String text,
    CustomerStatus status,
    CustomerType type,
    String city,
    int page,
    int size
) {}
