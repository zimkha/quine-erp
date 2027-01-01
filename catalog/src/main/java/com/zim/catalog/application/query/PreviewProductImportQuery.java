package com.zim.catalog.application.query;

import com.zim.shared.domain.TenantId;

public record PreviewProductImportQuery(TenantId tenantId, byte[] content) {}
