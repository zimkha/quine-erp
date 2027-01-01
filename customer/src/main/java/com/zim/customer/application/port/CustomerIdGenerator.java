package com.zim.customer.application.port;

import com.zim.customer.domain.valueobject.CustomerId;

@FunctionalInterface
public interface CustomerIdGenerator {

  CustomerId generate();
}
