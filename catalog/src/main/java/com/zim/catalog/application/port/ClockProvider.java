package com.zim.catalog.application.port;

import java.time.Instant;

/** The current time. */
@FunctionalInterface
public interface ClockProvider {

  Instant now();
}
