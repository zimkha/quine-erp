package com.zim.customer.infrastructure.persistence.mapper;

import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.model.CustomerDetails;
import com.zim.customer.domain.model.CustomerStatus;
import com.zim.customer.domain.model.CustomerType;
import com.zim.customer.domain.valueobject.Address;
import com.zim.customer.domain.valueobject.City;
import com.zim.customer.domain.valueobject.CustomerCode;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.customer.domain.valueobject.CustomerName;
import com.zim.customer.domain.valueobject.CustomerNote;
import com.zim.customer.domain.valueobject.EmailAddress;
import com.zim.customer.domain.valueobject.PhoneNumber;
import com.zim.customer.domain.valueobject.TaxIdentifier;
import com.zim.customer.infrastructure.persistence.entity.CustomerEntity;
import com.zim.customer.application.result.CustomerResult;
import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.TenantId;

public class CustomerPersistenceMapper {

  public CustomerEntity toEntity(Customer customer) {
    CustomerResult values = CustomerResult.from(customer);
    return new CustomerEntity(
        values.customerId(), customer.tenantId().value(), values.code(),
        values.type(), values.name(), values.phone(), values.email(),
        values.address(), values.city(), values.taxIdentifier(), values.note(),
        values.status(), values.createdAt(), customer.createdBy().value());
  }

  public Customer toDomain(CustomerEntity entity) {
    CustomerDetails details = new CustomerDetails(
        CustomerType.valueOf(entity.getType()),
        new CustomerName(entity.getName()),
        PhoneNumber.ofNullable(entity.getPhone()),
        EmailAddress.ofNullable(entity.getEmail()),
        Address.ofNullable(entity.getAddress()),
        City.ofNullable(entity.getCity()),
        TaxIdentifier.ofNullable(entity.getTaxIdentifier()),
        CustomerNote.ofNullable(entity.getNote()));
    return Customer.reconstitute(
        new CustomerId(entity.getId()), new TenantId(entity.getTenantId()),
        new CustomerCode(entity.getCode()), details,
        CustomerStatus.valueOf(entity.getStatus()), entity.getCreatedAt(),
        new ActorId(entity.getCreatedBy()), entity.getVersion());
  }
}
