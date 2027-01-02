package com.zim.supplier.presentation.rest;

import com.zim.supplier.application.command.CreateSupplierCommand;
import com.zim.supplier.application.exception.SupplierNotFoundException;
import com.zim.supplier.application.handler.CreateSupplierHandler;
import com.zim.supplier.application.handler.GetSupplierHandler;
import com.zim.supplier.application.handler.ListSuppliersHandler;
import com.zim.supplier.application.query.ListSuppliersQuery;
import com.zim.supplier.application.result.SupplierPage;
import com.zim.supplier.application.result.SupplierResult;
import com.zim.supplier.domain.model.SupplierStatus;
import com.zim.supplier.presentation.rest.exception.SupplierApiExceptionHandler;
import com.zim.shared.actor.ActorId;
import com.zim.shared.actor.CurrentActorProvider;
import com.zim.shared.domain.TenantId;
import com.zim.shared.tenant.CurrentTenantProvider;
import com.zim.shared.tenant.TenantNotResolvedException;
import com.zim.shared.web.WebSharedConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SupplierController.class)
@Import({
    SupplierController.class,
    SupplierApiExceptionHandler.class,
    WebSharedConfiguration.class
})
class SupplierControllerTest {

  @Autowired
  MockMvc mockMvc;

  @MockitoBean
  CreateSupplierHandler create;
  @MockitoBean
  GetSupplierHandler getSupplier;
  @MockitoBean
  ListSuppliersHandler list;
  @MockitoBean
  CurrentTenantProvider currentTenant;
  @MockitoBean
  CurrentActorProvider currentActor;

  private final TenantId tenant = TenantId.generate();
  private final ActorId actor = new ActorId(UUID.randomUUID());
  private final SupplierResult supplier = new SupplierResult(UUID.randomUUID(),
      "FOU-000001", "Awa", null, null, null, null, null, null, null, null,
      "ACTIVE", Instant.parse("2027-01-01T10:00:00Z"), 0);

  @BeforeEach
  void setUp() {
    when(currentTenant.currentTenant()).thenReturn(tenant);
    when(currentActor.currentActor()).thenReturn(actor);
  }

  @Test
  void shouldCreateAndIgnoreWhatTheCallerMayNotChoose() throws Exception {
    when(create.handle(any())).thenReturn(supplier);

    create("{\"name\":\"Awa\",\"tenantId\":\"" + UUID.randomUUID()
        + "\",\"createdBy\":\"" + UUID.randomUUID()
        + "\",\"status\":\"INACTIVE\",\"version\":9}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.length()").value(14))
        .andExpect(jsonPath("$.code").value("FOU-000001"))
        .andExpect(jsonPath("$.phone").isEmpty())
        .andExpect(jsonPath("$.createdBy").doesNotExist())
        .andExpect(jsonPath("$.tenantId").doesNotExist());

    var command = ArgumentCaptor.forClass(CreateSupplierCommand.class);
    verify(create).handle(command.capture());
    assertThat(command.getValue().tenantId()).isEqualTo(tenant);
    assertThat(command.getValue().actorId()).isEqualTo(actor);
  }

  /** The response is built from strings in a row: each one is checked. */
  @Test
  void shouldAnswerEveryFieldUnderItsOwnName() throws Exception {
    UUID id = UUID.randomUUID();
    when(getSupplier.handle(any())).thenReturn(new SupplierResult(id,
        "GROS-1", "Diop SARL", "+221770000001", "a@diop.sn",
        "Rue 1", "Thiès", "Sénégal", "NINEA-1", 30, "Note", "INACTIVE",
        Instant.parse("2027-01-01T10:00:00Z"), 7));

    mockMvc.perform(get("/api/suppliers/" + id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.supplierId").value(id.toString()))
        .andExpect(jsonPath("$.code").value("GROS-1"))
        .andExpect(jsonPath("$.name").value("Diop SARL"))
        .andExpect(jsonPath("$.phone").value("+221770000001"))
        .andExpect(jsonPath("$.email").value("a@diop.sn"))
        .andExpect(jsonPath("$.address").value("Rue 1"))
        .andExpect(jsonPath("$.city").value("Thiès"))
        .andExpect(jsonPath("$.country").value("Sénégal"))
        .andExpect(jsonPath("$.paymentTermDays").value(30))
        .andExpect(jsonPath("$.taxIdentifier").value("NINEA-1"))
        .andExpect(jsonPath("$.note").value("Note"))
        .andExpect(jsonPath("$.status").value("INACTIVE"))
        .andExpect(jsonPath("$.createdAt").value("2027-01-01T10:00:00Z"))
        .andExpect(jsonPath("$.version").value(7));
  }

  @Test
  void shouldTakeAPaymentTermAsANumberLeftToTheDomain() throws Exception {
    when(create.handle(any())).thenReturn(supplier);
    create("{\"name\":\"Awa\",\"paymentTermDays\":30.5,\"country\":\"Mali\"}")
        .andExpect(status().isCreated());

    var command = ArgumentCaptor.forClass(CreateSupplierCommand.class);
    verify(create).handle(command.capture());
    assertThat(command.getValue().paymentTermDays()).isEqualByComparingTo("30.5");
    assertThat(command.getValue().country()).isEqualTo("Mali");
    create("{\"name\":\"Awa\",\"paymentTermDays\":\"soon\"}")
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldRefuseMissingOrTooLongFields() throws Exception {
    for (String body : new String[] {"{}", "{\"name\":\" \"}", "not json",
        "{\"name\":\"" + "n".repeat(201) + "\"}",
        "{\"name\":\"a\",\"code\":\"" + "c".repeat(31) + "\"}",
        "{\"name\":\"a\",\"phone\":\"" + "1".repeat(31) + "\"}",
        "{\"name\":\"a\",\"note\":\"" + "n".repeat(1001) + "\"}",
        "{\"name\":\"a\",\"email\":\"" + "e".repeat(255) + "\"}",
        "{\"name\":\"a\",\"address\":\"" + "a".repeat(251) + "\"}",
        "{\"name\":\"a\",\"city\":\"" + "c".repeat(101) + "\"}",
        "{\"name\":\"a\",\"country\":\"" + "c".repeat(101) + "\"}",
        "{\"name\":\"a\",\"taxIdentifier\":\"" + "t".repeat(51) + "\"}"}) {
      create(body)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
    verifyNoInteractions(create);
  }

  @Test
  void shouldPassTheFiltersAndDefaults() throws Exception {
    when(list.handle(new ListSuppliersQuery(
        tenant, null, null, null, 0, 20)))
        .thenReturn(new SupplierPage(List.of(supplier), 0, 20, 1));
    when(list.handle(new ListSuppliersQuery(tenant, "awa",
        SupplierStatus.ACTIVE, "Thiès", 2, 100)))
        .thenReturn(new SupplierPage(List.of(), 2, 100, 0));

    mockMvc.perform(get("/api/suppliers").header("X-Store-Id", "ignored"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].name").value("Awa"))
        .andExpect(jsonPath("$.totalElements").value(1));
    mockMvc.perform(get("/api/suppliers").queryParam("q", " awa ")
            .queryParam("status", "ACTIVE")
            .queryParam("city", " Thiès ").queryParam("page", "2")
            .queryParam("size", "100"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(2));
  }

  @Test
  void shouldRefuseBadParametersWithoutEchoingThem() throws Exception {
    String[][] refusals = {
        {"status: unknown value", "status", "", "active", "secret-1f9d"},
        {"q: must be readable text", "q", "a\u0000"},
        {"city: must be readable text", "city", "a\u0000"},
        {"q: must be at most 200 characters", "q", "a".repeat(201)},
        {"city: must be at most 100 characters", "city", "a".repeat(101)},
        {"page: must be between 0 and 1000000", "page", "-1", "1000001", "x"},
        {"size: must be between 1 and 100", "size", "0", "101", "x"}};
    for (String[] refusal : refusals) {
      for (int i = 2; i < refusal.length; i++) {
        refused(refusal[0], refusal[1], refusal[i]);
      }
    }
    refused("status: unknown value", "status", "ACTIVE", "INACTIVE");
    verifyNoInteractions(list);
  }

  @Test
  void shouldAnswerNotFoundAndUnauthenticated() throws Exception {
    when(getSupplier.handle(any())).thenThrow(new SupplierNotFoundException());
    mockMvc.perform(get("/api/suppliers/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("SUPPLIER_NOT_FOUND"));
    mockMvc.perform(get("/api/suppliers/not-a-uuid"))
        .andExpect(status().isBadRequest());

    when(currentTenant.currentTenant())
        .thenThrow(new TenantNotResolvedException());
    mockMvc.perform(get("/api/suppliers"))
        .andExpect(status().isUnauthorized());
  }

  private ResultActions create(String body) throws Exception {
    return mockMvc.perform(post("/api/suppliers")
        .contentType(MediaType.APPLICATION_JSON).content(body));
  }

  private void refused(String message, String name, String... values)
      throws Exception {
    mockMvc.perform(get("/api/suppliers").queryParam(name, values))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.message").value(message));
  }
}
