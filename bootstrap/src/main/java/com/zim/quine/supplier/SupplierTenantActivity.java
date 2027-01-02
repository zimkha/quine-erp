package com.zim.quine.supplier;

import com.zim.supplier.application.port.TenantActivity;
import com.zim.organization.application.handler.CheckTenantIsActiveHandler;
import com.zim.shared.domain.TenantId;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
class SupplierTenantActivity implements TenantActivity {

  private final CheckTenantIsActiveHandler check;

  SupplierTenantActivity(CheckTenantIsActiveHandler check) {
    this.check = Objects.requireNonNull(check);
  }

  @Override
  public void requireActive(TenantId tenantId) {
    check.handle(tenantId);
  }
}
