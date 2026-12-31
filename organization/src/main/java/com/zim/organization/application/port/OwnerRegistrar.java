package com.zim.organization.application.port;

/**
 * Creates the owner of a freshly registered tenant. It runs inside the
 * registration transaction: a failure propagates as is and rolls the whole
 * registration back (nothing is created). The password is the raw value from
 * the request; the implementation must hash it and never log it. It also
 * attaches the owner to the headquarters.
 */
@FunctionalInterface
public interface OwnerRegistrar {

  void register(OwnerRegistration registration);
}
