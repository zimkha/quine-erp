package com.zim.customer.domain.model;

import com.zim.customer.domain.valueobject.Address;
import com.zim.customer.domain.valueobject.City;
import com.zim.customer.domain.valueobject.CustomerName;
import com.zim.customer.domain.valueobject.CustomerNote;
import com.zim.customer.domain.valueobject.EmailAddress;
import com.zim.customer.domain.valueobject.PhoneNumber;
import com.zim.customer.domain.valueobject.TaxIdentifier;

import java.util.Objects;

/** What a user may change about a customer. Every field but type and name is optional. */
public record CustomerDetails(
    CustomerType type,
    CustomerName name,
    PhoneNumber phone,
    EmailAddress email,
    Address address,
    City city,
    TaxIdentifier taxIdentifier,
    CustomerNote note
) {

  public CustomerDetails {
    Objects.requireNonNull(type);
    Objects.requireNonNull(name);
  }
}
