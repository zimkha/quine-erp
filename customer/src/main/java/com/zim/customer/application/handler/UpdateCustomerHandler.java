package com.zim.customer.application.handler;

import com.zim.customer.application.command.UpdateCustomerCommand;
import com.zim.customer.application.exception.CustomerNotFoundException;
import com.zim.customer.application.port.ClockProvider;
import com.zim.customer.application.port.DomainEventPublisher;
import com.zim.customer.application.port.EventIdGenerator;
import com.zim.customer.application.port.TenantActivity;
import com.zim.customer.application.result.CustomerResult;
import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.model.CustomerDetails;
import com.zim.customer.domain.model.CustomerType;
import com.zim.customer.domain.repository.CustomerRepository;
import com.zim.customer.domain.rule.CustomerPhoneMustBeUniqueRule;
import com.zim.customer.domain.valueobject.Address;
import com.zim.customer.domain.valueobject.City;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.customer.domain.valueobject.CustomerName;
import com.zim.customer.domain.valueobject.CustomerNote;
import com.zim.customer.domain.valueobject.EmailAddress;
import com.zim.customer.domain.valueobject.PhoneNumber;
import com.zim.customer.domain.valueobject.TaxIdentifier;
import com.zim.shared.domain.BusinessRuleViolationException;

import java.util.Objects;

public class UpdateCustomerHandler {

  private final CustomerRepository customers;
  private final TenantActivity tenantActivity;
  private final EventIdGenerator eventIds;
  private final ClockProvider clock;
  private final DomainEventPublisher events;

  public UpdateCustomerHandler(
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

  public CustomerResult handle(UpdateCustomerCommand command) {
    // Ownership first (404), then values (422), the organization, the version
    // and the absence of change, and last the phone (409).
    Customer customer = customers
        .findById(command.tenantId(), new CustomerId(command.customerId()))
        .orElseThrow(() -> new CustomerNotFoundException());
    CustomerDetails details = new CustomerDetails(
        CustomerType.parse(command.type()),
        new CustomerName(command.name()),
        PhoneNumber.ofNullable(command.phone()),
        EmailAddress.ofNullable(command.email()),
        Address.ofNullable(command.address()),
        City.ofNullable(command.city()),
        TaxIdentifier.ofNullable(command.taxIdentifier()),
        CustomerNote.ofNullable(command.note()));

    tenantActivity.requireActive(command.tenantId());
    customer.changeDetails(command.expectedVersion(), details,
        command.actorId(), eventIds.generate(), clock.now());
    if (details.phone() != null) {
      CustomerPhoneMustBeUniqueRule unique = new CustomerPhoneMustBeUniqueRule(
          customers.existsByPhoneOnAnotherCustomer(
              command.tenantId(), details.phone(), customer.id()));
      if (unique.isBroken()) {
        throw new BusinessRuleViolationException(unique);
      }
    }
    Customer saved = customers.update(customer);
    events.publish(customer.pullDomainEvents());
    return CustomerResult.from(saved);
  }
}
