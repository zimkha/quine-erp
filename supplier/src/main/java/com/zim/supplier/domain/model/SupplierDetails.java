package com.zim.supplier.domain.model;

import com.zim.supplier.domain.valueobject.Address;
import com.zim.supplier.domain.valueobject.City;
import com.zim.supplier.domain.valueobject.Country;
import com.zim.supplier.domain.valueobject.SupplierName;
import com.zim.supplier.domain.valueobject.PaymentTerm;
import com.zim.supplier.domain.valueobject.SupplierNote;
import com.zim.shared.value.EmailAddress;
import com.zim.shared.value.PhoneNumber;
import com.zim.supplier.domain.valueobject.TaxIdentifier;

import java.util.Objects;

/** What a user may change about a supplier. Every field but the name is optional. */
public record SupplierDetails(
    SupplierName name,
    PhoneNumber phone,
    EmailAddress email,
    Address address,
    City city,
    Country country,
    TaxIdentifier taxIdentifier,
    PaymentTerm paymentTerm,
    SupplierNote note
) {

  public SupplierDetails {
    Objects.requireNonNull(name);
  }
}
