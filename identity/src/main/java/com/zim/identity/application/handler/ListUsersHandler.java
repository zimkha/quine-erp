package com.zim.identity.application.handler;

import com.zim.identity.application.port.TenantUserReader;
import com.zim.identity.application.query.ListUsersQuery;
import com.zim.identity.application.result.UserPage;

import java.util.Objects;

public class ListUsersHandler {

  private final TenantUserReader reader;

  public ListUsersHandler(TenantUserReader reader) {
    this.reader = Objects.requireNonNull(reader);
  }

  public UserPage handle(ListUsersQuery query) {
    return reader.find(query);
  }
}
