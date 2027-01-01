package com.zim.customer.application.handler;

import com.zim.customer.application.exception.CustomerNotFoundException;
import com.zim.customer.application.port.TenantActivity;
import com.zim.customer.application.query.GetCustomerQuery;
import com.zim.customer.application.result.CustomerResult;
import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.repository.CustomerRepository;
import com.zim.customer.domain.valueobject.CustomerId;

import java.util.Objects;

public class GetCustomerHandler {

  private final CustomerRepository customers;
  private final TenantActivity tenantActivity;

  public GetCustomerHandler(
      CustomerRepository customers, TenantActivity tenantActivity
  ) {
    this.customers = Objects.requireNonNull(customers);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
  }

  public CustomerResult handle(GetCustomerQuery query) {
    // Ownership first (404), then the organization.
    Customer customer = customers
        .findById(query.tenantId(), new CustomerId(query.customerId()))
        .orElseThrow(CustomerNotFoundException::new);
    tenantActivity.requireActive(query.tenantId());
    return CustomerResult.from(customer);
  }
}
