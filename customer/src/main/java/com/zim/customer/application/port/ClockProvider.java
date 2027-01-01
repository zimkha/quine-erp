package com.zim.customer.application.port;

import java.time.Instant;

@FunctionalInterface
public interface ClockProvider {

  Instant now();
}
