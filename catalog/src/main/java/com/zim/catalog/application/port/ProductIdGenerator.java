package com.zim.catalog.application.port;

import com.zim.catalog.domain.valueobject.ProductId;

/** New product ids. */
@FunctionalInterface
public interface ProductIdGenerator {

  ProductId generate();
}
