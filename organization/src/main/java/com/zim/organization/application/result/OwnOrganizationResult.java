package com.zim.organization.application.result;

import java.util.List;
import java.util.UUID;

public record OwnOrganizationResult(
    UUID organizationId,
    String organizationName,
    String legalName,
    String currencyCode,
    String status,
    UUID headquartersId,
    List<Store> stores
) {

  public record Store(
      UUID storeId,
      String storeCode,
      String storeName,
      boolean active
  ) {
  }
}
