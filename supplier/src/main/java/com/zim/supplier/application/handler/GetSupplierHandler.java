package com.zim.supplier.application.handler;

import com.zim.supplier.application.exception.SupplierNotFoundException;
import com.zim.supplier.application.port.TenantActivity;
import com.zim.supplier.application.query.GetSupplierQuery;
import com.zim.supplier.application.result.SupplierResult;
import com.zim.supplier.domain.model.Supplier;
import com.zim.supplier.domain.repository.SupplierRepository;
import com.zim.supplier.domain.valueobject.SupplierId;

import java.util.Objects;

public class GetSupplierHandler {

  private final SupplierRepository suppliers;
  private final TenantActivity tenantActivity;

  public GetSupplierHandler(
      SupplierRepository suppliers, TenantActivity tenantActivity
  ) {
    this.suppliers = Objects.requireNonNull(suppliers);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
  }

  public SupplierResult handle(GetSupplierQuery query) {
    // Ownership first (404), then the organization.
    Supplier supplier = suppliers
        .findById(query.tenantId(), new SupplierId(query.supplierId()))
        .orElseThrow(SupplierNotFoundException::new);
    tenantActivity.requireActive(query.tenantId());
    return SupplierResult.from(supplier);
  }
}
