package com.zim.organization.application.result;

import com.zim.organization.domain.model.Organization;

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

  public static OwnOrganizationResult from(Organization organization) {
    return new OwnOrganizationResult(
        organization.id().value(),
        organization.name().value(),
        organization.legalName().value(),
        organization.currency().value(),
        organization.status().name(),
        organization.stores().stream()
            .filter(com.zim.organization.domain.model.Store::isHeadquarters)
            .findFirst()
            .orElseThrow()
            .id()
            .value(),
        organization.stores().stream()
            .map(store -> new Store(
                store.id().value(),
                store.code().value(),
                store.name().value(),
                store.isActive()))
            .toList()
    );
  }
}
