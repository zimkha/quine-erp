package com.zim.quine.customer;

import com.zim.customer.application.port.TenantActivity;
import com.zim.organization.application.handler.CheckTenantIsActiveHandler;
import com.zim.shared.domain.TenantId;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
class CustomerTenantActivity implements TenantActivity {

  private final CheckTenantIsActiveHandler check;

  CustomerTenantActivity(CheckTenantIsActiveHandler check) {
    this.check = Objects.requireNonNull(check);
  }

  @Override
  public void requireActive(TenantId tenantId) {
    check.handle(tenantId);
  }
}
