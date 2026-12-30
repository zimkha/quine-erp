package com.zim.organization.application.handler;

import com.zim.organization.application.port.PlatformAuditEntry;
import com.zim.organization.application.result.PlatformActionResult;
import com.zim.shared.domain.StoreId;

import java.util.Objects;
import java.util.UUID;

public class PlatformReactivateStoreHandler {

  private final PlatformOrganizationAction action;

  public PlatformReactivateStoreHandler(PlatformOrganizationAction action) {
    this.action = Objects.requireNonNull(action);
  }

  public PlatformActionResult handle(
      UUID organizationId,
      UUID storeId,
      UUID actorId
  ) {
    StoreId store = new StoreId(storeId);
    return action.run(organizationId, storeId, actorId,
        PlatformAuditEntry.Action.STORE_REACTIVATED, null,
        (organization, eventId, occurredAt) ->
            organization.reactivateStore(store, eventId, occurredAt));
  }
}
