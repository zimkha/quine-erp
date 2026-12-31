package com.zim.organization.application.handler;

import com.zim.organization.application.port.PlatformAuditEntry;
import com.zim.organization.application.result.PlatformActionResult;
import com.zim.shared.domain.StoreId;

import java.util.Objects;
import java.util.UUID;

public class PlatformDeactivateStoreHandler {

  private final PlatformOrganizationAction action;

  public PlatformDeactivateStoreHandler(PlatformOrganizationAction action) {
    this.action = Objects.requireNonNull(action);
  }

  public PlatformActionResult handle(
      UUID organizationId,
      UUID storeId,
      UUID actorId
  ) {
    StoreId store = new StoreId(storeId);
    return action.run(organizationId, storeId, actorId,
        PlatformAuditEntry.Action.STORE_DEACTIVATED, null,
        (organization, eventId, occurredAt) ->
            organization.deactivateStore(store, eventId, occurredAt));
  }
}
