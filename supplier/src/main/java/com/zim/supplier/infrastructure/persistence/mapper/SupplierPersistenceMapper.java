package com.zim.supplier.infrastructure.persistence.mapper;

import com.zim.supplier.domain.model.Supplier;
import com.zim.supplier.domain.model.SupplierDetails;
import com.zim.supplier.domain.model.SupplierStatus;
import com.zim.supplier.domain.valueobject.Address;
import com.zim.supplier.domain.valueobject.City;
import com.zim.supplier.domain.valueobject.Country;
import com.zim.supplier.domain.valueobject.PaymentTerm;
import com.zim.supplier.domain.valueobject.SupplierCode;
import com.zim.supplier.domain.valueobject.SupplierId;
import com.zim.supplier.domain.valueobject.SupplierName;
import com.zim.supplier.domain.valueobject.SupplierNote;
import com.zim.shared.value.EmailAddress;
import com.zim.shared.value.PhoneNumber;
import com.zim.supplier.domain.valueobject.TaxIdentifier;
import com.zim.supplier.infrastructure.persistence.entity.SupplierEntity;
import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.TenantId;

public class SupplierPersistenceMapper {

  /** From the aggregate, never from an output that may be masked one day. */
  public SupplierEntity toEntity(Supplier supplier) {
    SupplierDetails details = supplier.details();
    return new SupplierEntity(
        supplier.id().value(),
        supplier.tenantId().value(),
        supplier.code().value(),
        details.name().value(),
        details.phone() == null ? null : details.phone().value(),
        details.email() == null ? null : details.email().value(),
        details.address() == null ? null : details.address().value(),
        details.city() == null ? null : details.city().value(),
        details.country() == null ? null : details.country().value(),
        details.taxIdentifier() == null
            ? null : details.taxIdentifier().value(),
        details.paymentTerm() == null ? null : details.paymentTerm().days(),
        details.note() == null ? null : details.note().value(),
        supplier.status().name(),
        supplier.createdAt(),
        supplier.createdBy().value());
  }

  public Supplier toDomain(SupplierEntity entity) {
    SupplierDetails details = new SupplierDetails(
        new SupplierName(entity.getName()),
        PhoneNumber.ofNullable(entity.getPhone()),
        EmailAddress.ofNullable(entity.getEmail()),
        Address.ofNullable(entity.getAddress()),
        City.ofNullable(entity.getCity()),
        Country.ofNullable(entity.getCountry()),
        TaxIdentifier.ofNullable(entity.getTaxIdentifier()),
        entity.getPaymentTermDays() == null
            ? null : new PaymentTerm(entity.getPaymentTermDays()),
        SupplierNote.ofNullable(entity.getNote()));
    return Supplier.reconstitute(
        new SupplierId(entity.getId()), new TenantId(entity.getTenantId()),
        new SupplierCode(entity.getCode()), details,
        SupplierStatus.valueOf(entity.getStatus()), entity.getCreatedAt(),
        new ActorId(entity.getCreatedBy()), entity.getVersion());
  }
}
