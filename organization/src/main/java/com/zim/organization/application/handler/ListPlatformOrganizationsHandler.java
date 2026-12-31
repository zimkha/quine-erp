package com.zim.organization.application.handler;

import com.zim.organization.application.port.PlatformOrganizationReader;
import com.zim.organization.application.result.PlatformOrganizationPage;

import java.util.Objects;

public class ListPlatformOrganizationsHandler {

  private final PlatformOrganizationReader reader;

  public ListPlatformOrganizationsHandler(PlatformOrganizationReader reader) {
    this.reader = Objects.requireNonNull(reader);
  }

  public PlatformOrganizationPage handle(String status, int page, int size) {
    return reader.find(status, page, size);
  }
}
