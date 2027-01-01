package com.zim.identity.presentation.rest;

import com.zim.identity.application.handler.AttachUserToStoreHandler;
import com.zim.identity.application.handler.ChangeUserRoleHandler;
import com.zim.identity.application.handler.CreateUserHandler;
import com.zim.identity.application.handler.DeactivateUserHandler;
import com.zim.identity.application.handler.ListUsersHandler;
import com.zim.identity.application.handler.ReactivateUserHandler;
import com.zim.identity.application.query.ListUsersQuery;
import com.zim.identity.application.query.ListUsersQuery.Paging;
import com.zim.identity.application.result.TenantUserResult;
import com.zim.identity.application.result.UserPage;
import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.presentation.rest.exception.IdentityApiExceptionHandler;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.shared.tenant.CurrentTenantProvider;
import com.zim.shared.web.WebSharedConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({
    UserController.class,
    IdentityApiExceptionHandler.class,
    WebSharedConfiguration.class
})
class UserControllerTest {

  @Autowired
  MockMvc mockMvc;

  @MockitoBean
  CurrentTenantProvider currentTenant;
  @MockitoBean
  ListUsersHandler list;
  @MockitoBean
  DeactivateUserHandler deactivate;
  @MockitoBean
  ReactivateUserHandler reactivate;
  @MockitoBean
  ChangeUserRoleHandler changeRole;
  @MockitoBean
  CreateUserHandler create;
  @MockitoBean
  AttachUserToStoreHandler attach;

  private final TenantId tenant = TenantId.generate();

  @BeforeEach
  void setUp() {
    when(currentTenant.currentTenant()).thenReturn(tenant);
    when(list.handle(any()))
        .thenReturn(new UserPage(List.of(), 0, 0, 0));
  }

  @Test
  void shouldAnswerThePageShape() throws Exception {
    UUID user = UUID.randomUUID();
    UUID store = UUID.randomUUID();
    when(list.handle(any())).thenReturn(new UserPage(List.of(
        new TenantUserResult(user, "awa@example.com", "STAFF", true,
            List.of(store))), 1, 20, 21));

    mockMvc.perform(get("/api/users?page=1").header("X-Store-Id", "ignored"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(4))
        .andExpect(jsonPath("$.items[0].length()").value(5))
        .andExpect(jsonPath("$.items[0].userId").value(user.toString()))
        .andExpect(jsonPath("$.items[0].storeIds[0]").value(store.toString()))
        .andExpect(jsonPath("$.page").value(1))
        .andExpect(jsonPath("$.size").value(20))
        .andExpect(jsonPath("$.totalElements").value(21));
  }

  @Test
  void shouldPassEveryFilter() throws Exception {
    UUID store = UUID.randomUUID();

    assertThat(asked("q", " Diop ", "role", "STAFF", "active", "false",
        "storeId", store.toString().toUpperCase(), "page", "2", "size", "100"))
        .isEqualTo(new ListUsersQuery(tenant, "Diop", Role.STAFF, false,
            new StoreId(store), new Paging(2, 100)));
    assertThat(asked("role", "OWNER", "active", "true", "q", "  "))
        .isEqualTo(new ListUsersQuery(
            tenant, null, Role.OWNER, true, null, null));
  }

  @Test
  void shouldPageOnlyWhenAParameterIsPresent() throws Exception {
    assertThat(asked().paging()).isNull();
    assertThat(asked("page", "").paging()).isEqualTo(new Paging(0, 20));
    assertThat(asked("size", "").paging()).isEqualTo(new Paging(0, 20));
    assertThat(asked("page", "3").paging()).isEqualTo(new Paging(3, 20));
    assertThat(asked("size", "5").paging()).isEqualTo(new Paging(0, 5));
  }

  @Test
  void shouldRefuseInvalidValuesWithoutEchoingThem() throws Exception {
    String[][] refusals = {
        {"role: unknown value", "role", "ADMIN", "staff", "", "secret-1f9d"},
        {"active: unknown value", "active", "TRUE", "1", "", "secret-1f9d"},
        {"storeId: must be a valid UUID", "storeId", "", "1-1-1-1-1", "secret-1f9d"},
        {"q: must be readable text", "q", "a\u0000b"},
        {"q: must be at most 200 characters", "q", "a".repeat(201)},
        {"page: must be between 0 and 1000000", "page", "-1", "1000001", "x", " "},
        {"size: must be between 1 and 100", "size", "0", "101", "x"}};

    for (String[] refusal : refusals) {
      for (int i = 2; i < refusal.length; i++) {
        refused(refusal[0], refusal[1], refusal[i]);
      }
    }
    verifyNoInteractions(list);
  }

  @Test
  void shouldRefuseARepeatedFilter() throws Exception {
    String store = UUID.randomUUID().toString();

    refused("role: unknown value", "role", "STAFF", "MANAGER");
    refused("active: unknown value", "active", "true", "false");
    refused("storeId: must be a valid UUID", "storeId", store, store);
    refused("page: must be between 0 and 1000000", "page", "0", "1");
    refused("size: must be between 1 and 100", "size", "1", "2");
    verifyNoInteractions(list);
  }

  private void refused(String message, String name, String... values)
      throws Exception {
    mockMvc.perform(get("/api/users").queryParam(name, values))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.message").value(message));
  }

  /** The query the handler receives for these name and value pairs. */
  private ListUsersQuery asked(String... pairs) throws Exception {
    clearInvocations(list);
    var request = get("/api/users");
    for (int i = 0; i < pairs.length; i += 2) {
      request.queryParam(pairs[i], pairs[i + 1]);
    }
    mockMvc.perform(request).andExpect(status().isOk());
    var query = ArgumentCaptor.forClass(ListUsersQuery.class);
    verify(list).handle(query.capture());
    return query.getValue();
  }
}
