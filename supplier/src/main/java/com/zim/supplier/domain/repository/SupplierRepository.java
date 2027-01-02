package com.zim.supplier.domain.repository;

import com.zim.supplier.domain.model.Supplier;
import com.zim.supplier.domain.valueobject.SupplierCode;
import com.zim.supplier.domain.valueobject.SupplierId;
import com.zim.shared.value.PhoneNumber;
import com.zim.shared.domain.TenantId;

import java.util.Optional;

public interface SupplierRepository {

  /** Refuses a code or a phone number the tenant already uses. */
  void add(Supplier supplier);

  Optional<Supplier> findById(TenantId tenantId, SupplierId supplierId);

  boolean existsByCode(TenantId tenantId, SupplierCode code);

  boolean existsByPhone(TenantId tenantId, PhoneNumber phone);
}
