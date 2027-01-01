package com.zim.catalog.application.command;

import com.zim.shared.domain.TenantId;

public record ImportProductsCommand(TenantId tenantId, byte[] content) {}
