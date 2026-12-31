package com.zim.quine.store;

import com.zim.identity.application.port.TenantActivity;
import com.zim.organization.application.handler.CheckTenantIsActiveHandler;
import com.zim.shared.domain.TenantId;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
class OrganizationTenantActivity implements TenantActivity {

  private final CheckTenantIsActiveHandler check;

  OrganizationTenantActivity(CheckTenantIsActiveHandler check) {
    this.check = Objects.requireNonNull(check);
  }

  @Override
  public void requireActive(TenantId tenantId) {
    check.handle(tenantId);
  }
}
