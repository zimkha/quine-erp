package com.zim.shared.web;

import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.shared.store.CurrentStoreProvider;
import com.zim.shared.store.StoreNotFoundException;
import com.zim.shared.store.StoreNotSelectedException;
import com.zim.shared.tenant.CurrentTenantProvider;
import com.zim.shared.tenant.TenantNotResolvedException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T11c-1: the contract of a store-scoped endpoint, on a probe controller since
 * no business module has one yet. It is the model to copy.
 */
@WebMvcTest(StoreScopedEndpointTest.StoreScopedController.class)
@Import({
    StoreScopedEndpointTest.StoreScopedController.class,
    WebSharedConfiguration.class
})
class StoreScopedEndpointTest {

  private static final String URL = "/api/test/store-scoped";

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private CurrentTenantProvider tenantProvider;

  @MockitoBean
  private CurrentStoreProvider storeProvider;

  @MockitoBean
  private ProbeHandler handler;

  @Test
  void shouldPutTheProvidedTenantAndStoreInTheCommand() throws Exception {
    TenantId tenant = TenantId.generate();
    StoreId store = StoreId.generate();
    when(tenantProvider.currentTenant()).thenReturn(tenant);
    when(storeProvider.currentStore()).thenReturn(store);

    send("""
        {"name": "x", "storeId": "%s", "tenantId": "%s"}
        """.formatted(StoreId.generate(), TenantId.generate()))
        .andExpect(status().isOk());

    ArgumentCaptor<ProbeCommand> command =
        ArgumentCaptor.forClass(ProbeCommand.class);
    verify(handler).handle(command.capture());
    assertThat(command.getValue())
        .isEqualTo(new ProbeCommand(tenant, store, "x"));
  }

  @Test
  void shouldValidateTheBodyBeforeResolvingAnything() throws Exception {
    send("{\"name\": \"\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    verifyNoInteractions(tenantProvider, storeProvider, handler);
  }

  @Test
  void shouldResolveTheTenantBeforeTheStore() throws Exception {
    when(tenantProvider.currentTenant())
        .thenThrow(new TenantNotResolvedException());

    send("{\"name\": \"x\"}")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("TENANT_NOT_RESOLVED"))
        .andExpect(header().string(
            "WWW-Authenticate",
            GenericExceptionAdvice.WWW_AUTHENTICATE_VALUE));
    verifyNoInteractions(storeProvider, handler);
  }

  @Test
  void shouldAnswer400WhenNoStoreIsSelected() throws Exception {
    when(tenantProvider.currentTenant()).thenReturn(TenantId.generate());
    when(storeProvider.currentStore())
        .thenThrow(new StoreNotSelectedException());

    send("{\"name\": \"x\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("STORE_NOT_SELECTED"))
        .andExpect(jsonPath("$.message").value(
            "A store must be selected with the X-Store-Id header"))
        .andExpect(header().doesNotExist("WWW-Authenticate"));
    verifyNoInteractions(handler);
  }

  @Test
  void shouldAnswer404WhenTheStoreIsNotAccessible() throws Exception {
    when(tenantProvider.currentTenant()).thenReturn(TenantId.generate());
    when(storeProvider.currentStore()).thenThrow(new StoreNotFoundException());

    send("{\"name\": \"x\"}")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("STORE_NOT_FOUND"))
        .andExpect(jsonPath("$.message").value("Store not found"));
    verifyNoInteractions(handler);
  }

  private ResultActions send(String body) throws Exception {
    return mockMvc.perform(
        post(URL).contentType(MediaType.APPLICATION_JSON).content(body));
  }

  record ProbeBody(@NotBlank String name) {
  }

  record ProbeCommand(TenantId tenantId, StoreId storeId, String name) {
  }

  interface ProbeHandler {

    void handle(ProbeCommand command);
  }

  @RestController
  static class StoreScopedController {

    private final CurrentTenantProvider tenantProvider;
    private final CurrentStoreProvider storeProvider;
    private final ProbeHandler handler;

    StoreScopedController(
        CurrentTenantProvider tenantProvider,
        CurrentStoreProvider storeProvider,
        ProbeHandler handler
    ) {
      this.tenantProvider = tenantProvider;
      this.storeProvider = storeProvider;
      this.handler = handler;
    }

    @PostMapping(URL)
    void create(@Valid @RequestBody ProbeBody body) {
      TenantId tenant = tenantProvider.currentTenant();
      StoreId store = storeProvider.currentStore();
      handler.handle(new ProbeCommand(tenant, store, body.name()));
    }
  }
}
