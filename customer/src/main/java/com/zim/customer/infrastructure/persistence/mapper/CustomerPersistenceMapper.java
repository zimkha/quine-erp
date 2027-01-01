package com.zim.customer.infrastructure.persistence.mapper;

import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.model.CustomerDetails;
import com.zim.customer.domain.model.CustomerStatus;
import com.zim.customer.domain.model.CustomerType;
import com.zim.customer.domain.model.LastChange;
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
import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.TenantId;

public class CustomerPersistenceMapper {

  /** From the aggregate, never from an output that may be masked one day. */
  public CustomerEntity toEntity(Customer customer) {
    CustomerDetails details = customer.details();
    return new CustomerEntity(
        customer.id().value(),
        customer.tenantId().value(),
        customer.code().value(),
        details.type().name(),
        details.name().value(),
        details.phone() == null ? null : details.phone().value(),
        details.email() == null ? null : details.email().value(),
        details.address() == null ? null : details.address().value(),
        details.city() == null ? null : details.city().value(),
        details.taxIdentifier() == null
            ? null : details.taxIdentifier().value(),
        details.note() == null ? null : details.note().value(),
        customer.status().name(),
        customer.createdAt(),
        customer.createdBy().value(),
        customer.lastChange() == null ? null : customer.lastChange().at(),
        customer.lastChange() == null
            ? null : customer.lastChange().by().value());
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
        new ActorId(entity.getCreatedBy()),
        entity.getUpdatedAt() == null ? null : new LastChange(
            entity.getUpdatedAt(), new ActorId(entity.getUpdatedBy())),
        entity.getVersion());
  }
}
