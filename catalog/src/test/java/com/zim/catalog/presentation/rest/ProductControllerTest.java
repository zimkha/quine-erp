package com.zim.catalog.presentation.rest;

import com.zim.catalog.application.command.CreateProductCommand;
import com.zim.catalog.application.command.UpdateProductCommand;
import com.zim.catalog.application.exception.ProductNotFoundException;
import com.zim.catalog.application.handler.CreateProductHandler;
import com.zim.catalog.application.handler.DeactivateProductHandler;
import com.zim.catalog.application.handler.GetProductHandler;
import com.zim.catalog.application.handler.ListProductsHandler;
import com.zim.catalog.application.handler.ReactivateProductHandler;
import com.zim.catalog.application.handler.UpdateProductHandler;
import com.zim.catalog.application.query.ListProductsQuery;
import com.zim.catalog.application.result.ProductPage;
import com.zim.catalog.application.result.ProductResult;
import com.zim.catalog.domain.model.ProductStatus;
import com.zim.catalog.domain.rule.ProductMustNotBeAlreadyInactiveRule;
import com.zim.catalog.domain.rule.ProductSkuMustBeUniqueRule;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import com.zim.catalog.presentation.rest.exception.CatalogApiExceptionHandler;
import com.zim.shared.domain.BusinessRule;
import com.zim.shared.domain.BusinessRuleViolationException;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import({
    ProductController.class,
    CatalogApiExceptionHandler.class,
    WebSharedConfiguration.class
})
class ProductControllerTest {

  private static final String VALID =
      "{\"sku\":\"SKU-1\",\"name\":\"Ciment\",\"unit\":\"BAG\"}";

  @Autowired
  MockMvc mockMvc;

  @MockitoBean
  CreateProductHandler create;
  @MockitoBean
  GetProductHandler getProduct;
  @MockitoBean
  ListProductsHandler list;
  @MockitoBean
  CurrentTenantProvider currentTenant;

  @MockitoBean
  UpdateProductHandler update;
  @MockitoBean
  DeactivateProductHandler deactivate;
  @MockitoBean
  ReactivateProductHandler reactivate;

  private final TenantId tenant = TenantId.generate();
  private final ProductResult product = new ProductResult(UUID.randomUUID(),
      "SKU-1", "Ciment", null, "BAG", "ACTIVE",
      Instant.parse("2026-12-31T10:00:00Z"), 0);

  @BeforeEach
  void setUp() {
    when(currentTenant.currentTenant()).thenReturn(tenant);
  }

  @Test
  void shouldCreateAndIgnoreWhatTheCallerMayNotChoose() throws Exception {
    when(create.handle(any())).thenReturn(product);

    create("{\"sku\":\"SKU-1\",\"name\":\"Ciment\",\"unit\":\"BAG\","
        + "\"tenantId\":\"" + UUID.randomUUID() + "\",\"status\":\"INACTIVE\","
        + "\"productId\":\"" + UUID.randomUUID() + "\"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.length()").value(8))
        .andExpect(jsonPath("$.productId").value(product.productId().toString()))
        .andExpect(jsonPath("$.status").value("ACTIVE"))
        .andExpect(jsonPath("$.description").isEmpty())
        .andExpect(jsonPath("$.tenantId").doesNotExist());

    var command = ArgumentCaptor.forClass(CreateProductCommand.class);
    verify(create).handle(command.capture());
    assertThat(command.getValue().tenantId()).isEqualTo(tenant);
  }

  @Test
  void shouldRefuseMissingOrTooLongFields() throws Exception {
    create("{}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.message").value("name: must not be blank; "
            + "sku: must not be blank; unit: must not be blank"));
    create("{\"sku\":\"" + "A".repeat(81)
        + "\",\"name\":\"n\",\"unit\":\"BAG\"}")
        .andExpect(status().isBadRequest());
    create("not json").andExpect(status().isBadRequest());
    verifyNoInteractions(create);
  }

  @Test
  void shouldMapHandlerRefusals() throws Exception {
    when(create.handle(any())).thenAnswer(call -> {
      UnitOfMeasure.parse("TONNE");
      return null;
    });
    create(VALID)
        .andExpect(status().is(422))
        .andExpect(jsonPath("$.code").value("INVALID_UNIT"));

    doThrow(new BusinessRuleViolationException(
        new ProductSkuMustBeUniqueRule(true))).when(create).handle(any());
    create(VALID)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PRODUCT_SKU_ALREADY_EXISTS"));
  }

  @Test
  void shouldPageWithDefaultsAndRefuseBadParameters() throws Exception {
    when(list.handle(new ListProductsQuery(tenant, null, null, null, 0, 20)))
        .thenReturn(new ProductPage(List.of(product), 0, 20, 1));

    mockMvc.perform(get("/api/products").header("X-Store-Id", "ignored"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].sku").value("SKU-1"))
        .andExpect(jsonPath("$.totalElements").value(1));

    for (String query : new String[] {
        "size=0", "size=101", "size=abc", "page=-1", "page=1000001"}) {
      mockMvc.perform(get("/api/products?" + query))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
  }

  @Test
  void shouldLimitTheNameAndTheDescription() throws Exception {
    create("{\"sku\":\"A\",\"name\":\"" + "n".repeat(201)
        + "\",\"unit\":\"BAG\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    create("{\"sku\":\"A\",\"name\":\"n\",\"unit\":\"BAG\",\"description\":\""
        + "d".repeat(2001) + "\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    verifyNoInteractions(create);
  }

  @Test
  void shouldUseFixedPagingMessagesAndAcceptTheBounds() throws Exception {
    mockMvc.perform(get("/api/products?page=secret-1f9d"))
        .andExpect(jsonPath("$.message").value("page: must be between 0 and 1000000"));
    mockMvc.perform(get("/api/products?size=101"))
        .andExpect(jsonPath("$.message").value("size: must be between 1 and 100"));
    when(list.handle(new ListProductsQuery(tenant, null, null, null, 1_000_000, 100)))
        .thenReturn(new ProductPage(List.of(), 1_000_000, 100, 0));
    mockMvc.perform(get("/api/products?page=1000000&size=100"))
        .andExpect(status().isOk());
  }

  @Test
  void shouldAnswerTheOrganizationState() throws Exception {
    BusinessRule suspended = mock(BusinessRule.class);
    when(suspended.code()).thenReturn("ORGANIZATION_SUSPENDED");
    when(suspended.message()).thenReturn("The organization is not active");
    doThrow(new BusinessRuleViolationException(suspended)).when(list).handle(any());

    mockMvc.perform(get("/api/products"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ORGANIZATION_SUSPENDED"));
  }

  @Test
  void shouldAnswerNotFoundAndMalformedIds() throws Exception {
    when(getProduct.handle(any())).thenThrow(new ProductNotFoundException());

    mockMvc.perform(get("/api/products/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"))
        .andExpect(jsonPath("$.message").value("Product not found"));
    mockMvc.perform(get("/api/products/nope"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldFailClosedWithoutATenant() throws Exception {
    when(currentTenant.currentTenant())
        .thenThrow(new TenantNotResolvedException());

    create(VALID).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/products")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/products/" + UUID.randomUUID()))
        .andExpect(status().isUnauthorized());
    verifyNoInteractions(create, list, getProduct);
  }

  @Test
  void shouldUpdateWithTheReadVersionAndIgnoreTheRest() throws Exception {
    when(update.handle(any())).thenReturn(product);
    UUID id = UUID.randomUUID();

    change(id, "{\"name\":\"Fer\",\"unit\":\"BAG\",\"version\":3,"
        + "\"sku\":\"OTHER\",\"status\":\"INACTIVE\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.version").value(0));

    verify(update).handle(
        new UpdateProductCommand(tenant, id, "Fer", null, "BAG", 3));
  }

  @Test
  void shouldRequireTheVersionAndTheName() throws Exception {
    change(UUID.randomUUID(), "{\"unit\":\"BAG\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message")
            .value("name: must not be blank; version: must not be null"));
    verifyNoInteractions(update);
  }

  @Test
  void shouldRouteTheActionsAndMapTheirRefusals() throws Exception {
    when(deactivate.handle(any())).thenReturn(product);
    when(reactivate.handle(any())).thenThrow(new ProductNotFoundException());
    String base = "/api/products/" + UUID.randomUUID();

    mockMvc.perform(post(base + "/deactivation")).andExpect(status().isOk());
    mockMvc.perform(post(base + "/reactivation"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
    doThrow(new BusinessRuleViolationException(
        new ProductMustNotBeAlreadyInactiveRule(ProductStatus.INACTIVE)))
        .when(deactivate).handle(any());
    mockMvc.perform(post(base + "/deactivation"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PRODUCT_ALREADY_INACTIVE"));
  }

  @Test
  void shouldAnswer404ForAnUnknownProductOnUpdateAndDeactivation() throws Exception {
    when(update.handle(any())).thenThrow(new ProductNotFoundException());
    when(deactivate.handle(any())).thenThrow(new ProductNotFoundException());
    UUID id = UUID.randomUUID();

    change(id, "{\"name\":\"Fer\",\"unit\":\"BAG\",\"version\":0}")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
    mockMvc.perform(post("/api/products/" + id + "/deactivation"))
        .andExpect(status().isNotFound());
  }

  @Test
  void shouldPassTheSearchAndRefuseBadFilters() throws Exception {
    when(list.handle(new ListProductsQuery(
        tenant, "béton", ProductStatus.ACTIVE, null, 0, 20)))
        .thenReturn(new ProductPage(List.of(product), 0, 20, 1));

    mockMvc.perform(get("/api/products")
            .queryParam("q", "  béton ").queryParam("status", "ACTIVE"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1));
    mockMvc.perform(get("/api/products").queryParam("status", ""))
        .andExpect(jsonPath("$.message").value("status: unknown value"));
    mockMvc.perform(get("/api/products").queryParam("status", "secret-1f9d"))
        .andExpect(jsonPath("$.message").value("status: unknown value"));
    mockMvc.perform(get("/api/products").queryParam("q", "a\u0000"))
        .andExpect(jsonPath("$.message").value("q: must be readable text"));
    mockMvc.perform(get("/api/products").queryParam("q", "a".repeat(201)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("q: must be at most 200 characters"));
  }

  @Test
  void shouldPassTheUnitAndRefuseAnUnknownOne() throws Exception {
    when(list.handle(new ListProductsQuery(
        tenant, null, null, UnitOfMeasure.BAG, 0, 20)))
        .thenReturn(new ProductPage(List.of(product), 0, 20, 1));

    mockMvc.perform(get("/api/products").queryParam("unit", "BAG"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1));
    for (String[] values : new String[][] {
        {"TONNE"}, {"bag"}, {""}, {"secret-1f9d"}, {"BAG", "KG"}}) {
      mockMvc.perform(get("/api/products").queryParam("unit", values))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
          .andExpect(jsonPath("$.message").value("unit: unknown value"));
    }
  }

  private ResultActions change(UUID id, String body) throws Exception {
    return mockMvc.perform(put("/api/products/" + id)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }

  private ResultActions create(String body) throws Exception {
    return mockMvc.perform(post("/api/products")
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }
}
