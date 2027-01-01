package com.zim.catalog.presentation.rest;

import com.zim.catalog.application.command.CreateProductCommand;
import com.zim.catalog.application.command.DeactivateProductCommand;
import com.zim.catalog.application.command.ReactivateProductCommand;
import com.zim.catalog.application.command.UpdateProductCommand;
import com.zim.catalog.application.handler.CreateProductHandler;
import com.zim.catalog.application.handler.DeactivateProductHandler;
import com.zim.catalog.application.handler.GetProductHandler;
import com.zim.catalog.application.handler.ListProductsHandler;
import com.zim.catalog.application.handler.ReactivateProductHandler;
import com.zim.catalog.application.handler.UpdateProductHandler;
import com.zim.catalog.application.query.GetProductQuery;
import com.zim.catalog.application.query.ListProductsQuery;
import com.zim.catalog.domain.model.ProductStatus;
import com.zim.catalog.presentation.rest.request.CreateProductRequest;
import com.zim.catalog.presentation.rest.request.UpdateProductRequest;
import com.zim.catalog.presentation.rest.response.ProductListResponse;
import com.zim.catalog.presentation.rest.response.ProductResponse;
import com.zim.shared.tenant.CurrentTenantProvider;
import com.zim.shared.web.InvalidQueryParameterException;
import com.zim.shared.web.QueryParameters;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

/** Tenant-scoped: the catalog is common to all the stores of a tenant. */
@RestController
@RequestMapping("/api/products")
public class ProductController {

  private static final int MAX_SIZE = 100;
  private static final int MAX_PAGE = 1_000_000;
  private static final int MAX_QUERY = 200;

  private final CreateProductHandler create;
  private final GetProductHandler get;
  private final ListProductsHandler list;
  private final UpdateProductHandler update;
  private final DeactivateProductHandler deactivate;
  private final ReactivateProductHandler reactivate;
  private final CurrentTenantProvider currentTenant;

  public ProductController(
      CreateProductHandler create,
      GetProductHandler get,
      ListProductsHandler list,
      UpdateProductHandler update,
      DeactivateProductHandler deactivate,
      ReactivateProductHandler reactivate,
      CurrentTenantProvider currentTenant
  ) {
    this.update = Objects.requireNonNull(update);
    this.deactivate = Objects.requireNonNull(deactivate);
    this.reactivate = Objects.requireNonNull(reactivate);
    this.create = Objects.requireNonNull(create);
    this.get = Objects.requireNonNull(get);
    this.list = Objects.requireNonNull(list);
    this.currentTenant = Objects.requireNonNull(currentTenant);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ProductResponse create(
      @Valid @RequestBody CreateProductRequest request
  ) {
    return ProductResponse.from(create.handle(new CreateProductCommand(
        currentTenant.currentTenant(), request.sku(), request.name(),
        request.description(), request.unit())));
  }

  @GetMapping
  public ProductListResponse list(
      @RequestParam(name = "q", required = false) String q,
      @RequestParam(name = "status", required = false) String status,
      @RequestParam(name = "page", defaultValue = "0") String page,
      @RequestParam(name = "size", defaultValue = "20") String size
  ) {
    return ProductListResponse.from(list.handle(new ListProductsQuery(
        currentTenant.currentTenant(),
        text(q),
        status(status),
        QueryParameters.integer("page", page, 0, MAX_PAGE),
        QueryParameters.integer("size", size, 1, MAX_SIZE))));
  }

  @PutMapping("/{productId}")
  public ProductResponse update(
      @PathVariable("productId") UUID productId,
      @Valid @RequestBody UpdateProductRequest request
  ) {
    return ProductResponse.from(update.handle(new UpdateProductCommand(
        currentTenant.currentTenant(), productId, request.name(),
        request.description(), request.unit(), request.version())));
  }

  @PostMapping("/{productId}/deactivation")
  public ProductResponse deactivate(@PathVariable("productId") UUID productId) {
    return ProductResponse.from(deactivate.handle(
        new DeactivateProductCommand(currentTenant.currentTenant(), productId)));
  }

  @PostMapping("/{productId}/reactivation")
  public ProductResponse reactivate(@PathVariable("productId") UUID productId) {
    return ProductResponse.from(reactivate.handle(
        new ReactivateProductCommand(currentTenant.currentTenant(), productId)));
  }

  @GetMapping("/{productId}")
  public ProductResponse get(@PathVariable("productId") UUID productId) {
    return ProductResponse.from(get.handle(
        new GetProductQuery(currentTenant.currentTenant(), productId)));
  }

  private static ProductStatus status(String value) {
    if (value == null) {
      return null;
    }
    return Arrays.stream(ProductStatus.values())
        .filter(status -> status.name().equals(value))
        .findFirst()
        .orElseThrow(() ->
            new InvalidQueryParameterException("status: unknown value"));
  }

  private static String text(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String text = value.strip();
    if (text.chars().anyMatch(Character::isISOControl)) {
      throw new InvalidQueryParameterException("q: must be readable text");
    }
    if (text.length() > MAX_QUERY) {
      throw new InvalidQueryParameterException(
          "q: must be at most " + MAX_QUERY + " characters");
    }
    return text;
  }
}
