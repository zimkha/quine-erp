package com.zim.catalog.presentation.rest;

import com.zim.catalog.application.command.ImportProductsCommand;
import com.zim.catalog.application.handler.ImportProductsHandler;
import com.zim.catalog.application.handler.PreviewProductImportHandler;
import com.zim.catalog.application.query.PreviewProductImportQuery;
import com.zim.catalog.presentation.rest.response.ProductImportResponse;
import com.zim.shared.tenant.CurrentTenantProvider;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;

/** Tenant-scoped bulk creation. The file's name and type are ignored. */
@RestController
@RequestMapping("/api/products/imports")
public class ProductImportController {

  private final ImportProductsHandler importProducts;
  private final PreviewProductImportHandler preview;
  private final CurrentTenantProvider currentTenant;

  public ProductImportController(
      ImportProductsHandler importProducts,
      PreviewProductImportHandler preview,
      CurrentTenantProvider currentTenant
  ) {
    this.importProducts = Objects.requireNonNull(importProducts);
    this.preview = Objects.requireNonNull(preview);
    this.currentTenant = Objects.requireNonNull(currentTenant);
  }

  @PostMapping
  public ProductImportResponse importProducts(
      @RequestPart(name = "file", required = false) MultipartFile file
  ) {
    byte[] content = content(file);
    return ProductImportResponse.from(importProducts.handle(
        new ImportProductsCommand(currentTenant.currentTenant(), content)));
  }

  @PostMapping("/preview")
  public ProductImportResponse preview(
      @RequestPart(name = "file", required = false) MultipartFile file
  ) {
    byte[] content = content(file);
    return ProductImportResponse.from(preview.handle(
        new PreviewProductImportQuery(currentTenant.currentTenant(), content)));
  }

  private static byte[] content(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new MultipartException("Missing or empty part 'file'");
    }
    try {
      return file.getBytes();
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
  }
}
