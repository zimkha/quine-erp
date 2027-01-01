package com.zim.customer.application.query;

import com.zim.shared.domain.TenantId;

import java.util.UUID;

public record GetCustomerQuery(TenantId tenantId, UUID customerId) {}
