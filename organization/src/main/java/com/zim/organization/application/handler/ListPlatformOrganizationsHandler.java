package com.zim.organization.application.handler;

import com.zim.organization.application.port.OwnerContactLookup;
import com.zim.shared.domain.TenantId;
import java.util.Map;
import java.util.stream.Collectors;
import com.zim.organization.application.port.PlatformOrganizationReader;
import com.zim.organization.application.result.PlatformOrganizationPage;

import java.util.Objects;

public class ListPlatformOrganizationsHandler {

  private static final System.Logger LOG =
      System.getLogger(ListPlatformOrganizationsHandler.class.getName());

  private final PlatformOrganizationReader reader;

  private final OwnerContactLookup owners;

  public ListPlatformOrganizationsHandler(
      PlatformOrganizationReader reader,
      OwnerContactLookup owners
  ) {
    this.reader = Objects.requireNonNull(reader);
    this.owners = Objects.requireNonNull(owners);
  }

  public PlatformOrganizationPage handle(
      String status, String query, int page, int size
  ) {
    PlatformOrganizationPage found = reader.find(status, query, page, size);
    if (found.items().isEmpty()) {
      return found;
    }
    Map<TenantId, String> emails = owners.findOwnerEmails(found.items().stream()
        .map(item -> new TenantId(item.tenantId()))
        .collect(Collectors.toSet()));
    return new PlatformOrganizationPage(
        found.items().stream()
            .map(item -> withOwner(item, emails))
            .toList(),
        found.page(),
        found.size(),
        found.totalElements(),
        found.countsByStatus()
    );
  }

  private static PlatformOrganizationPage.Item withOwner(
      PlatformOrganizationPage.Item item,
      Map<TenantId, String> emails
  ) {
    String email = emails.get(new TenantId(item.tenantId()));
    if (email == null) {
      // The id only: an e-mail never goes to a log.
      LOG.log(System.Logger.Level.WARNING,
          "No owner found for organization {0}", item.organizationId());
    }
    return item.withOwnerEmail(email);
  }
}
