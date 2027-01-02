package com.zim.supplier.application.port;

import com.zim.supplier.domain.valueobject.SupplierId;

@FunctionalInterface
public interface SupplierIdGenerator {

  SupplierId generate();
}
