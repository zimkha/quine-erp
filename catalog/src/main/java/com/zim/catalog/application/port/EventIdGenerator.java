package com.zim.catalog.application.port;

import java.util.UUID;

/** New event ids. */
@FunctionalInterface
public interface EventIdGenerator {

  UUID generate();
}
