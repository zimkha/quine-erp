package com.zim.quine.catalog;

import com.zim.catalog.application.port.TenantActivity;
import com.zim.organization.application.handler.CheckTenantIsActiveHandler;
import com.zim.shared.domain.TenantId;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
class CatalogTenantActivity implements TenantActivity {

  private final CheckTenantIsActiveHandler check;

  CatalogTenantActivity(CheckTenantIsActiveHandler check) {
    this.check = Objects.requireNonNull(check);
  }

  @Override
  public void requireActive(TenantId tenantId) {
    check.handle(tenantId);
  }
}
