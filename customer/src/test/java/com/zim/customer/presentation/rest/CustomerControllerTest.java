package com.zim.customer.presentation.rest;

import com.zim.customer.application.command.CreateCustomerCommand;
import com.zim.customer.application.command.DeactivateCustomerCommand;
import com.zim.customer.application.command.UpdateCustomerCommand;
import com.zim.customer.application.exception.CustomerNotFoundException;
import com.zim.customer.application.handler.CreateCustomerHandler;
import com.zim.customer.application.handler.DeactivateCustomerHandler;
import com.zim.customer.application.handler.GetCustomerHandler;
import com.zim.customer.application.handler.ListCustomersHandler;
import com.zim.customer.application.handler.ReactivateCustomerHandler;
import com.zim.customer.application.handler.UpdateCustomerHandler;
import com.zim.customer.application.query.ListCustomersQuery;
import com.zim.customer.application.result.CustomerPage;
import com.zim.customer.application.result.CustomerResult;
import com.zim.customer.domain.model.CustomerStatus;
import com.zim.customer.domain.model.CustomerType;
import com.zim.customer.presentation.rest.exception.CustomerApiExceptionHandler;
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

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

@WebMvcTest(CustomerController.class)
@Import({
    CustomerController.class,
    CustomerApiExceptionHandler.class,
    WebSharedConfiguration.class
})
class CustomerControllerTest {

  @Autowired
  MockMvc mockMvc;

  @MockitoBean
  CreateCustomerHandler create;
  @MockitoBean
  GetCustomerHandler getCustomer;
  @MockitoBean
  ListCustomersHandler list;
  @MockitoBean
  UpdateCustomerHandler update;
  @MockitoBean
  DeactivateCustomerHandler deactivate;
  @MockitoBean
  ReactivateCustomerHandler reactivate;
  @MockitoBean
  CurrentTenantProvider currentTenant;
  @MockitoBean
  CurrentActorProvider currentActor;

  private final TenantId tenant = TenantId.generate();
  private final ActorId actor = new ActorId(UUID.randomUUID());
  private final CustomerResult customer = new CustomerResult(UUID.randomUUID(),
      "CLI-000001", "INDIVIDUAL", "Awa", null, null, null, null, null, null,
      "ACTIVE", Instant.parse("2027-01-01T10:00:00Z"), 0);

  @BeforeEach
  void setUp() {
    when(currentTenant.currentTenant()).thenReturn(tenant);
    when(currentActor.currentActor()).thenReturn(actor);
  }

  @Test
  void shouldCreateAndIgnoreWhatTheCallerMayNotChoose() throws Exception {
    when(create.handle(any())).thenReturn(customer);

    create("{\"name\":\"Awa\",\"tenantId\":\"" + UUID.randomUUID()
        + "\",\"createdBy\":\"" + UUID.randomUUID()
        + "\",\"status\":\"INACTIVE\",\"version\":9}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.length()").value(13))
        .andExpect(jsonPath("$.code").value("CLI-000001"))
        .andExpect(jsonPath("$.phone").isEmpty())
        .andExpect(jsonPath("$.createdBy").doesNotExist())
        .andExpect(jsonPath("$.tenantId").doesNotExist());

    var command = ArgumentCaptor.forClass(CreateCustomerCommand.class);
    verify(create).handle(command.capture());
    assertThat(command.getValue().tenantId()).isEqualTo(tenant);
    assertThat(command.getValue().actorId()).isEqualTo(actor);
  }

  /** The response is built from strings in a row: each one is checked. */
  @Test
  void shouldAnswerEveryFieldUnderItsOwnName() throws Exception {
    UUID id = UUID.randomUUID();
    when(getCustomer.handle(any())).thenReturn(new CustomerResult(id,
        "GROS-1", "COMPANY", "Diop SARL", "+221770000001", "a@diop.sn",
        "Rue 1", "Thiès", "NINEA-1", "Note", "INACTIVE",
        Instant.parse("2027-01-01T10:00:00Z"), 7));

    mockMvc.perform(get("/api/customers/" + id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.customerId").value(id.toString()))
        .andExpect(jsonPath("$.code").value("GROS-1"))
        .andExpect(jsonPath("$.type").value("COMPANY"))
        .andExpect(jsonPath("$.name").value("Diop SARL"))
        .andExpect(jsonPath("$.phone").value("+221770000001"))
        .andExpect(jsonPath("$.email").value("a@diop.sn"))
        .andExpect(jsonPath("$.address").value("Rue 1"))
        .andExpect(jsonPath("$.city").value("Thiès"))
        .andExpect(jsonPath("$.taxIdentifier").value("NINEA-1"))
        .andExpect(jsonPath("$.note").value("Note"))
        .andExpect(jsonPath("$.status").value("INACTIVE"))
        .andExpect(jsonPath("$.createdAt").value("2027-01-01T10:00:00Z"))
        .andExpect(jsonPath("$.version").value(7));
  }

  @Test
  void shouldRefuseMissingOrTooLongFields() throws Exception {
    for (String body : new String[] {"{}", "{\"name\":\" \"}", "not json",
        "{\"name\":\"" + "n".repeat(201) + "\"}",
        "{\"name\":\"a\",\"code\":\"" + "c".repeat(31) + "\"}",
        "{\"name\":\"a\",\"phone\":\"" + "1".repeat(31) + "\"}",
        "{\"name\":\"a\",\"note\":\"" + "n".repeat(1001) + "\"}"}) {
      create(body)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
    verifyNoInteractions(create);
  }

  @Test
  void shouldPassTheFiltersAndDefaults() throws Exception {
    when(list.handle(new ListCustomersQuery(
        tenant, null, null, null, null, 0, 20)))
        .thenReturn(new CustomerPage(List.of(customer), 0, 20, 1));
    when(list.handle(new ListCustomersQuery(tenant, "awa",
        CustomerStatus.ACTIVE, CustomerType.COMPANY, "Thiès", 2, 100)))
        .thenReturn(new CustomerPage(List.of(), 2, 100, 0));

    mockMvc.perform(get("/api/customers").header("X-Store-Id", "ignored"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].name").value("Awa"))
        .andExpect(jsonPath("$.totalElements").value(1));
    mockMvc.perform(get("/api/customers").queryParam("q", " awa ")
            .queryParam("status", "ACTIVE").queryParam("type", "COMPANY")
            .queryParam("city", " Thiès ").queryParam("page", "2")
            .queryParam("size", "100"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(2));
  }

  @Test
  void shouldRefuseBadParametersWithoutEchoingThem() throws Exception {
    String[][] refusals = {
        {"status: unknown value", "status", "", "active", "secret-1f9d"},
        {"type: unknown value", "type", "", "company"},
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
    refused("type: unknown value", "type", "COMPANY", "INDIVIDUAL");
    verifyNoInteractions(list);
  }

  @Test
  void shouldAnswerNotFoundAndUnauthenticated() throws Exception {
    when(getCustomer.handle(any())).thenThrow(new CustomerNotFoundException());
    mockMvc.perform(get("/api/customers/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("CUSTOMER_NOT_FOUND"));
    mockMvc.perform(get("/api/customers/not-a-uuid"))
        .andExpect(status().isBadRequest());

    when(currentTenant.currentTenant())
        .thenThrow(new TenantNotResolvedException());
    mockMvc.perform(get("/api/customers"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void shouldReplaceTheRecordAndPassAbsentFieldsAsCleared() throws Exception {
    when(update.handle(any())).thenReturn(customer);
    UUID id = UUID.randomUUID();

    put(id, "{\"type\":\"COMPANY\",\"name\":\"Awa\",\"email\":null,"
        + "\"version\":3,\"code\":\"X\",\"status\":\"INACTIVE\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(13))
        .andExpect(jsonPath("$.updatedBy").doesNotExist());

    var command = ArgumentCaptor.forClass(UpdateCustomerCommand.class);
    verify(update).handle(command.capture());
    assertThat(command.getValue()).isEqualTo(new UpdateCustomerCommand(tenant,
        actor, id, "COMPANY", "Awa", null, null, null, null, null, null, 3));
  }

  @Test
  void shouldRequireTypeNameAndVersion() throws Exception {
    for (String body : new String[] {
        "{\"name\":\"a\",\"version\":0}",
        "{\"type\":null,\"name\":\"a\",\"version\":0}",
        "{\"type\":\"COMPANY\",\"version\":0}",
        "{\"type\":\"COMPANY\",\"name\":\"a\"}",
        "{\"type\":\"COMPANY\",\"name\":\"a\",\"version\":\"x\"}",
        "{\"type\":\"COMPANY\",\"name\":\"a\",\"version\":0,\"city\":\""
            + "c".repeat(101) + "\"}"}) {
      put(UUID.randomUUID(), body)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
    verifyNoInteractions(update);
  }

  @Test
  void shouldChangeTheStatusWithoutABody() throws Exception {
    when(deactivate.handle(any())).thenReturn(customer);
    when(reactivate.handle(any())).thenThrow(new CustomerNotFoundException());
    UUID id = UUID.randomUUID();

    mockMvc.perform(post("/api/customers/" + id + "/deactivation"))
        .andExpect(status().isOk());
    verify(deactivate).handle(
        new DeactivateCustomerCommand(tenant, actor, id));
    mockMvc.perform(post("/api/customers/" + id + "/reactivation"))
        .andExpect(status().isNotFound());
  }

  private ResultActions put(UUID id, String body) throws Exception {
    return mockMvc.perform(
        MockMvcRequestBuilders.put("/api/customers/" + id)
            .contentType(MediaType.APPLICATION_JSON).content(body));
  }

  private ResultActions create(String body) throws Exception {
    return mockMvc.perform(post("/api/customers")
        .contentType(MediaType.APPLICATION_JSON).content(body));
  }

  private void refused(String message, String name, String... values)
      throws Exception {
    mockMvc.perform(get("/api/customers").queryParam(name, values))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.message").value(message));
  }
}
