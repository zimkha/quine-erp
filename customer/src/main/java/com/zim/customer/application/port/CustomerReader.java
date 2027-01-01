package com.zim.customer.application.port;

import com.zim.customer.application.query.ListCustomersQuery;
import com.zim.customer.application.result.CustomerPage;

/** Pages of one tenant's customers, sorted by name then code. */
@FunctionalInterface
public interface CustomerReader {

  CustomerPage find(ListCustomersQuery query);
}
