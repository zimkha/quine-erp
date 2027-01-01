package com.zim.customer.application.handler;

import com.zim.customer.application.command.ReactivateCustomerCommand;
import com.zim.customer.application.exception.CustomerNotFoundException;
import com.zim.customer.application.port.ClockProvider;
import com.zim.customer.application.port.DomainEventPublisher;
import com.zim.customer.application.port.EventIdGenerator;
import com.zim.customer.application.port.TenantActivity;
import com.zim.customer.application.result.CustomerResult;
import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.repository.CustomerRepository;
import com.zim.customer.domain.valueobject.CustomerId;

import java.util.Objects;

public class ReactivateCustomerHandler {

  private final CustomerRepository customers;
  private final TenantActivity tenantActivity;
  private final EventIdGenerator eventIds;
  private final ClockProvider clock;
  private final DomainEventPublisher events;

  public ReactivateCustomerHandler(
      CustomerRepository customers,
      TenantActivity tenantActivity,
      EventIdGenerator eventIds,
      ClockProvider clock,
      DomainEventPublisher events
  ) {
    this.customers = Objects.requireNonNull(customers);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
    this.eventIds = Objects.requireNonNull(eventIds);
    this.clock = Objects.requireNonNull(clock);
    this.events = Objects.requireNonNull(events);
  }

  public CustomerResult handle(ReactivateCustomerCommand command) {
    Customer customer = customers
        .findById(command.tenantId(), new CustomerId(command.customerId()))
        .orElseThrow(() -> new CustomerNotFoundException());
    tenantActivity.requireActive(command.tenantId());
    customer.reactivate(command.actorId(), eventIds.generate(), clock.now());
    Customer saved = customers.update(customer);
    events.publish(customer.pullDomainEvents());
    return CustomerResult.from(saved);
  }
}
