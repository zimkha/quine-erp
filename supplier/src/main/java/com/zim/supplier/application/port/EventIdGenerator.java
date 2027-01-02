package com.zim.supplier.application.port;

import java.util.UUID;

@FunctionalInterface
public interface EventIdGenerator {

  UUID generate();
}
