package com.zim.customer.application.port;

import java.util.UUID;

@FunctionalInterface
public interface EventIdGenerator {

  UUID generate();
}
