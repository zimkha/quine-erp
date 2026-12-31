package com.zim.quine.store;

import com.zim.identity.application.port.TenantActivity;
import com.zim.organization.application.handler.CheckTenantCanManageUsersHandler;
import com.zim.shared.domain.TenantId;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
class OrganizationTenantActivity implements TenantActivity {

  private final CheckTenantCanManageUsersHandler check;

  OrganizationTenantActivity(CheckTenantCanManageUsersHandler check) {
    this.check = Objects.requireNonNull(check);
  }

  @Override
  public void requireActive(TenantId tenantId) {
    check.handle(tenantId);
  }
}
