package com.zim.supplier.application.handler;

import com.zim.supplier.application.port.SupplierReader;
import com.zim.supplier.application.port.TenantActivity;
import com.zim.supplier.application.query.ListSuppliersQuery;
import com.zim.supplier.application.result.SupplierPage;

import java.util.Objects;

public class ListSuppliersHandler {

  private final SupplierReader suppliers;
  private final TenantActivity tenantActivity;

  public ListSuppliersHandler(
      SupplierReader suppliers, TenantActivity tenantActivity
  ) {
    this.suppliers = Objects.requireNonNull(suppliers);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
  }

  public SupplierPage handle(ListSuppliersQuery query) {
    tenantActivity.requireActive(query.tenantId());
    return suppliers.find(query);
  }
}
