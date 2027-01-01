package com.zim.customer.presentation.rest;

import com.zim.customer.application.command.CreateCustomerCommand;
import com.zim.customer.application.command.DeactivateCustomerCommand;
import com.zim.customer.application.command.ReactivateCustomerCommand;
import com.zim.customer.application.command.UpdateCustomerCommand;
import com.zim.customer.application.handler.CreateCustomerHandler;
import com.zim.customer.application.handler.DeactivateCustomerHandler;
import com.zim.customer.application.handler.GetCustomerHandler;
import com.zim.customer.application.handler.ListCustomersHandler;
import com.zim.customer.application.handler.ReactivateCustomerHandler;
import com.zim.customer.application.handler.UpdateCustomerHandler;
import com.zim.customer.application.query.GetCustomerQuery;
import com.zim.customer.application.query.ListCustomersQuery;
import com.zim.customer.domain.model.CustomerStatus;
import com.zim.customer.domain.model.CustomerType;
import com.zim.customer.presentation.rest.request.CreateCustomerRequest;
import com.zim.customer.presentation.rest.request.UpdateCustomerRequest;
import com.zim.customer.presentation.rest.response.CustomerListResponse;
import com.zim.customer.presentation.rest.response.CustomerResponse;
import com.zim.shared.actor.CurrentActorProvider;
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

/** Tenant-scoped: customers are common to all the stores of a tenant. */
@RestController
@RequestMapping("/api/customers")
public class CustomerController {

  private static final int MAX_SIZE = 100;
  private static final int MAX_PAGE = 1_000_000;
  private static final int MAX_CITY = 100;

  private final CreateCustomerHandler create;
  private final GetCustomerHandler get;
  private final ListCustomersHandler list;
  private final UpdateCustomerHandler update;
  private final DeactivateCustomerHandler deactivate;
  private final ReactivateCustomerHandler reactivate;
  private final CurrentTenantProvider currentTenant;
  private final CurrentActorProvider currentActor;

  public CustomerController(
      CreateCustomerHandler create,
      GetCustomerHandler get,
      ListCustomersHandler list,
      UpdateCustomerHandler update,
      DeactivateCustomerHandler deactivate,
      ReactivateCustomerHandler reactivate,
      CurrentTenantProvider currentTenant,
      CurrentActorProvider currentActor
  ) {
    this.create = Objects.requireNonNull(create);
    this.get = Objects.requireNonNull(get);
    this.list = Objects.requireNonNull(list);
    this.update = Objects.requireNonNull(update);
    this.deactivate = Objects.requireNonNull(deactivate);
    this.reactivate = Objects.requireNonNull(reactivate);
    this.currentTenant = Objects.requireNonNull(currentTenant);
    this.currentActor = Objects.requireNonNull(currentActor);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public CustomerResponse create(
      @Valid @RequestBody CreateCustomerRequest request
  ) {
    return CustomerResponse.from(create.handle(new CreateCustomerCommand(
        currentTenant.currentTenant(), currentActor.currentActor(),
        request.code(), request.type(), request.name(), request.phone(),
        request.email(), request.address(), request.city(),
        request.taxIdentifier(), request.note())));
  }

  @GetMapping
  public CustomerListResponse list(
      @RequestParam(name = "q", required = false) String q,
      @RequestParam(name = "status", required = false) String status,
      @RequestParam(name = "type", required = false) String type,
      @RequestParam(name = "city", required = false) String city,
      @RequestParam(name = "page", defaultValue = "0") String page,
      @RequestParam(name = "size", defaultValue = "20") String size
  ) {
    return CustomerListResponse.from(list.handle(new ListCustomersQuery(
        currentTenant.currentTenant(),
        QueryParameters.text(q),
        value("status", status, CustomerStatus.values()),
        value("type", type, CustomerType.values()),
        QueryParameters.text("city", city, MAX_CITY),
        QueryParameters.integer("page", page, 0, MAX_PAGE),
        QueryParameters.integer("size", size, 1, MAX_SIZE))));
  }

  @GetMapping("/{customerId}")
  public CustomerResponse get(@PathVariable("customerId") UUID customerId) {
    return CustomerResponse.from(get.handle(
        new GetCustomerQuery(currentTenant.currentTenant(), customerId)));
  }

  @PutMapping("/{customerId}")
  public CustomerResponse update(
      @PathVariable("customerId") UUID customerId,
      @Valid @RequestBody UpdateCustomerRequest request
  ) {
    return CustomerResponse.from(update.handle(new UpdateCustomerCommand(
        currentTenant.currentTenant(), currentActor.currentActor(), customerId,
        request.type(), request.name(), request.phone(), request.email(),
        request.address(), request.city(), request.taxIdentifier(),
        request.note(), request.version())));
  }

  @PostMapping("/{customerId}/deactivation")
  public CustomerResponse deactivate(
      @PathVariable("customerId") UUID customerId
  ) {
    return CustomerResponse.from(deactivate.handle(new DeactivateCustomerCommand(
        currentTenant.currentTenant(), currentActor.currentActor(),
        customerId)));
  }

  @PostMapping("/{customerId}/reactivation")
  public CustomerResponse reactivate(
      @PathVariable("customerId") UUID customerId
  ) {
    return CustomerResponse.from(reactivate.handle(new ReactivateCustomerCommand(
        currentTenant.currentTenant(), currentActor.currentActor(),
        customerId)));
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
