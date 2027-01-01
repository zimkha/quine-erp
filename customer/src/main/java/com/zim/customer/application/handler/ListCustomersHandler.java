package com.zim.customer.application.handler;

import com.zim.customer.application.port.CustomerReader;
import com.zim.customer.application.port.TenantActivity;
import com.zim.customer.application.query.ListCustomersQuery;
import com.zim.customer.application.result.CustomerPage;

import java.util.Objects;

public class ListCustomersHandler {

  private final CustomerReader customers;
  private final TenantActivity tenantActivity;

  public ListCustomersHandler(
      CustomerReader customers, TenantActivity tenantActivity
  ) {
    this.customers = Objects.requireNonNull(customers);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
  }

  public CustomerPage handle(ListCustomersQuery query) {
    tenantActivity.requireActive(query.tenantId());
    return customers.find(query);
  }
}
