package com.zim.identity.application.handler;

import com.zim.identity.application.query.ListUsersQuery;
import com.zim.identity.application.result.UserPage;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ListUsersHandlerTest {

  @Test
  void shouldAskTheReader() {
    ListUsersQuery query = new ListUsersQuery(
        TenantId.generate(), null, null, null, null, null);
    UserPage page = new UserPage(List.of(), 0, 0, 0);

    var handler = new ListUsersHandler(asked -> {
      assertThat(asked).isEqualTo(query);
      return page;
    });

    assertThat(handler.handle(query)).isSameAs(page);
  }
}
