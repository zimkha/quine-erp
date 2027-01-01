package com.zim.catalog.application.handler;

import com.zim.catalog.application.importing.ProductImportValidator;
import com.zim.catalog.application.importing.ValidatedImport;
import com.zim.catalog.application.port.ProductFileReader;
import com.zim.catalog.application.port.TenantActivity;
import com.zim.catalog.application.query.PreviewProductImportQuery;
import com.zim.catalog.application.result.ProductImportReport;
import com.zim.catalog.domain.repository.ProductRepository;

import java.util.Objects;

/** What an import of the file would do. Writes nothing. */
public class PreviewProductImportHandler {

  private final ProductFileReader reader;
  private final ProductImportValidator validator;
  private final ProductRepository products;
  private final TenantActivity tenantActivity;

  public PreviewProductImportHandler(
      ProductFileReader reader,
      ProductImportValidator validator,
      ProductRepository products,
      TenantActivity tenantActivity
  ) {
    this.reader = Objects.requireNonNull(reader);
    this.validator = Objects.requireNonNull(validator);
    this.products = Objects.requireNonNull(products);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
  }

  public ProductImportReport handle(PreviewProductImportQuery query) {
    ValidatedImport file = validator.validate(reader.read(query.content()));
    tenantActivity.requireActive(query.tenantId());
    return file.report(
        products.findExistingSkus(query.tenantId(), file.skus()));
  }
}
