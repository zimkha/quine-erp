package com.zim.catalog.presentation.rest;

import com.zim.catalog.application.command.ImportProductsCommand;
import com.zim.catalog.application.exception.ImportHasInvalidRowsException;
import com.zim.catalog.application.exception.InvalidImportFileException;
import com.zim.catalog.application.handler.ImportProductsHandler;
import com.zim.catalog.application.handler.PreviewProductImportHandler;
import com.zim.catalog.application.result.ProductImportReport;
import com.zim.catalog.application.result.RowError;
import com.zim.catalog.application.result.SkippedRow;
import com.zim.catalog.presentation.rest.exception.CatalogApiExceptionHandler;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductImportController.class)
@Import({
    ProductImportController.class,
    CatalogApiExceptionHandler.class,
    WebSharedConfiguration.class
})
class ProductImportControllerTest {

  private static final String IMPORTS = "/api/products/imports";

  @Autowired
  MockMvc mockMvc;

  @MockitoBean
  ImportProductsHandler importProducts;
  @MockitoBean
  PreviewProductImportHandler preview;
  @MockitoBean
  CurrentTenantProvider currentTenant;

  private final TenantId tenant = TenantId.generate();
  private final ProductImportReport report = new ProductImportReport(
      2, 1, 1, 0, List.of(new SkippedRow(3, "B")), List.of());

  @BeforeEach
  void tenant() {
    when(currentTenant.currentTenant()).thenReturn(tenant);
  }

  @Test
  void shouldAnswerTheReportForTheCallersTenant() throws Exception {
    when(importProducts.handle(any())).thenReturn(report);
    when(preview.handle(any())).thenReturn(report);

    for (String path : new String[] {IMPORTS, IMPORTS + "/preview"}) {
      mockMvc.perform(multipart(path).file(file("abc")))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.length()").value(6))
          .andExpect(jsonPath("$.totalRows").value(2))
          .andExpect(jsonPath("$.createdCount").value(1))
          .andExpect(jsonPath("$.skippedCount").value(1))
          .andExpect(jsonPath("$.errorCount").value(0))
          .andExpect(jsonPath("$.skipped[0].row").value(3))
          .andExpect(jsonPath("$.skipped[0].sku").value("B"))
          .andExpect(jsonPath("$.errors").isEmpty());
    }

    var command = ArgumentCaptor.forClass(ImportProductsCommand.class);
    verify(importProducts).handle(command.capture());
    assertThat(command.getValue().tenantId()).isEqualTo(tenant);
    assertThat(command.getValue().content()).asString().isEqualTo("abc");
  }

  @Test
  void shouldRefuseAMissingOrEmptyFile() throws Exception {
    for (var request : List.of(
        multipart(IMPORTS),
        multipart(IMPORTS).file(file("")),
        multipart(IMPORTS + "/preview"),
        post(IMPORTS).contentType(MediaType.APPLICATION_JSON).content("{}"))) {
      mockMvc.perform(request)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
          .andExpect(jsonPath("$.message")
              .value("A non-empty multipart 'file' part is required"));
    }
    verifyNoInteractions(importProducts, preview);
  }

  @Test
  void shouldListTheRowsToCorrect() throws Exception {
    when(importProducts.handle(any())).thenThrow(
        new ImportHasInvalidRowsException(
            List.of(new RowError(2, "unit", "INVALID_UNIT", "A"))));

    mockMvc.perform(multipart(IMPORTS).file(file("abc")))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.length()").value(4))
        .andExpect(jsonPath("$.code").value("IMPORT_HAS_INVALID_ROWS"))
        .andExpect(jsonPath("$.message").exists())
        .andExpect(jsonPath("$.timestamp").exists())
        .andExpect(jsonPath("$.errors[0].row").value(2))
        .andExpect(jsonPath("$.errors[0].column").value("unit"))
        .andExpect(jsonPath("$.errors[0].code").value("INVALID_UNIT"))
        .andExpect(jsonPath("$.errors[0].sku").value("A"));
  }

  @Test
  void shouldMapAFileRefusalAndAnUnknownTenant() throws Exception {
    when(preview.handle(any()))
        .thenThrow(InvalidImportFileException.noRows());
    mockMvc.perform(multipart(IMPORTS + "/preview").file(file("abc")))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("IMPORT_NO_ROWS"));

    doThrow(new TenantNotResolvedException()).when(currentTenant)
        .currentTenant();
    mockMvc.perform(multipart(IMPORTS).file(file("abc")))
        .andExpect(status().isUnauthorized());
    verifyNoInteractions(importProducts);
  }

  private static MockMultipartFile file(String content) {
    return new MockMultipartFile(
        "file", "products.csv", "text/csv", content.getBytes());
  }
}
