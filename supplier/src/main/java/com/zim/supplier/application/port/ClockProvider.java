package com.zim.supplier.application.port;

import java.time.Instant;

@FunctionalInterface
public interface ClockProvider {

  Instant now();
}
