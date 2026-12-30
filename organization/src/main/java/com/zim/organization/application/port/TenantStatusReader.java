package com.zim.organization.application.port;

import com.zim.organization.domain.model.OrganizationStatus;
import com.zim.shared.domain.TenantId;

import java.util.Optional;

public interface TenantStatusReader {

  Optional<OrganizationStatus> statusOf(TenantId tenantId);
}
