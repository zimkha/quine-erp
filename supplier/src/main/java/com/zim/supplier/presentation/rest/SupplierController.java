package com.zim.supplier.presentation.rest;

import com.zim.supplier.application.command.CreateSupplierCommand;
import com.zim.supplier.application.handler.CreateSupplierHandler;
import com.zim.supplier.application.handler.GetSupplierHandler;
import com.zim.supplier.application.handler.ListSuppliersHandler;
import com.zim.supplier.application.query.GetSupplierQuery;
import com.zim.supplier.application.query.ListSuppliersQuery;
import com.zim.supplier.domain.model.SupplierStatus;
import com.zim.supplier.presentation.rest.request.CreateSupplierRequest;
import com.zim.supplier.presentation.rest.response.SupplierListResponse;
import com.zim.supplier.presentation.rest.response.SupplierResponse;
import com.zim.shared.actor.CurrentActorProvider;
import com.zim.shared.tenant.CurrentTenantProvider;
import com.zim.shared.web.InvalidQueryParameterException;
import com.zim.shared.web.QueryParameters;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

/** Tenant-scoped: suppliers are common to all the stores of a tenant. */
@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {

  private static final int MAX_SIZE = 100;
  private static final int MAX_PAGE = 1_000_000;
  private static final int MAX_CITY = 100;

  private final CreateSupplierHandler create;
  private final GetSupplierHandler get;
  private final ListSuppliersHandler list;
  private final CurrentTenantProvider currentTenant;
  private final CurrentActorProvider currentActor;

  public SupplierController(
      CreateSupplierHandler create,
      GetSupplierHandler get,
      ListSuppliersHandler list,
      CurrentTenantProvider currentTenant,
      CurrentActorProvider currentActor
  ) {
    this.create = Objects.requireNonNull(create);
    this.get = Objects.requireNonNull(get);
    this.list = Objects.requireNonNull(list);
    this.currentTenant = Objects.requireNonNull(currentTenant);
    this.currentActor = Objects.requireNonNull(currentActor);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public SupplierResponse create(
      @Valid @RequestBody CreateSupplierRequest request
  ) {
    return SupplierResponse.from(create.handle(new CreateSupplierCommand(
        currentTenant.currentTenant(), currentActor.currentActor(),
        request.code(), request.name(), request.phone(),
        request.email(), request.address(), request.city(),
        request.country(),
        request.taxIdentifier(), request.paymentTermDays(), request.note())));
  }

  @GetMapping
  public SupplierListResponse list(
      @RequestParam(name = "q", required = false) String q,
      @RequestParam(name = "status", required = false) String status,
      @RequestParam(name = "city", required = false) String city,
      @RequestParam(name = "page", defaultValue = "0") String page,
      @RequestParam(name = "size", defaultValue = "20") String size
  ) {
    return SupplierListResponse.from(list.handle(new ListSuppliersQuery(
        currentTenant.currentTenant(),
        QueryParameters.text(q),
        value("status", status, SupplierStatus.values()),
        QueryParameters.text("city", city, MAX_CITY),
        QueryParameters.integer("page", page, 0, MAX_PAGE),
        QueryParameters.integer("size", size, 1, MAX_SIZE))));
  }

  @GetMapping("/{supplierId}")
  public SupplierResponse get(@PathVariable("supplierId") UUID supplierId) {
    return SupplierResponse.from(get.handle(
        new GetSupplierQuery(currentTenant.currentTenant(), supplierId)));
  }

  private static <E extends Enum<E>> E value(String name, String value, E[] all) {
    if (value == null) {
      return null;
    }
    return Arrays.stream(all)
        .filter(constant -> constant.name().equals(value))
        .findFirst()
        .orElseThrow(() ->
            new InvalidQueryParameterException(name + ": unknown value"));
  }
}
