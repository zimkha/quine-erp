package com.zim.organization.application.port;

/** Append only, in the transaction of the action it records. */
@FunctionalInterface
public interface PlatformAuditTrail {

  void append(PlatformAuditEntry entry);
}
