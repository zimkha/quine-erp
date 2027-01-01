package com.zim.identity.application.port;

import com.zim.identity.application.query.ListUsersQuery;
import com.zim.identity.application.result.UserPage;

@FunctionalInterface
public interface TenantUserReader {

  /**
   * The tenant's users matching the filters, oldest first, each with all the
   * stores they are on.
   */
  UserPage find(ListUsersQuery query);
}
