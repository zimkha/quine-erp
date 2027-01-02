package com.zim.supplier.application.port;

import com.zim.supplier.application.query.ListSuppliersQuery;
import com.zim.supplier.application.result.SupplierPage;

/** Pages of one tenant's suppliers, sorted by name then code. */
@FunctionalInterface
public interface SupplierReader {

  SupplierPage find(ListSuppliersQuery query);
}
