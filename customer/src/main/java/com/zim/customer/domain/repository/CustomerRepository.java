package com.zim.customer.domain.repository;

import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.valueobject.CustomerCode;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.customer.domain.valueobject.PhoneNumber;
import com.zim.shared.domain.TenantId;

import java.util.Optional;

public interface CustomerRepository {

  /** Refuses a code or a phone number the tenant already uses. */
  void add(Customer customer);

  /** Returns the saved customer with its new version. */
  Customer update(Customer customer);

  Optional<Customer> findById(TenantId tenantId, CustomerId customerId);

  boolean existsByCode(TenantId tenantId, CustomerCode code);

  boolean existsByPhone(TenantId tenantId, PhoneNumber phone);

  /** Never counts the customer's own row, which another request may just have changed. */
  boolean existsByPhoneOnAnotherCustomer(
      TenantId tenantId, PhoneNumber phone, CustomerId customerId);
}
