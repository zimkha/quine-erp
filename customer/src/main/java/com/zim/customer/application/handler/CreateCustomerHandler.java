package com.zim.customer.application.handler;

import com.zim.customer.application.command.CreateCustomerCommand;
import com.zim.customer.application.port.ClockProvider;
import com.zim.customer.application.port.CustomerCodeSequence;
import com.zim.customer.application.port.CustomerIdGenerator;
import com.zim.customer.application.port.DomainEventPublisher;
import com.zim.customer.application.port.EventIdGenerator;
import com.zim.customer.application.port.TenantActivity;
import com.zim.customer.application.result.CustomerResult;
import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.model.CustomerDetails;
import com.zim.customer.domain.model.CustomerType;
import com.zim.customer.domain.repository.CustomerRepository;
import com.zim.customer.domain.rule.CustomerCodeMustBeUniqueRule;
import com.zim.customer.domain.rule.CustomerPhoneMustBeUniqueRule;
import com.zim.customer.domain.valueobject.Address;
import com.zim.customer.domain.valueobject.City;
import com.zim.customer.domain.valueobject.CustomerCode;
import com.zim.customer.domain.valueobject.CustomerName;
import com.zim.customer.domain.valueobject.CustomerNote;
import com.zim.customer.domain.valueobject.EmailAddress;
import com.zim.customer.domain.valueobject.PhoneNumber;
import com.zim.customer.domain.valueobject.TaxIdentifier;
import com.zim.shared.domain.BusinessRule;
import com.zim.shared.domain.BusinessRuleViolationException;

import java.util.Objects;

public class CreateCustomerHandler {

  private final CustomerRepository customers;
  private final TenantActivity tenantActivity;
  private final CustomerCodeSequence codes;
  private final CustomerIdGenerator customerIds;
  private final EventIdGenerator eventIds;
  private final ClockProvider clock;
  private final DomainEventPublisher events;

  public CreateCustomerHandler(
      CustomerRepository customers,
      TenantActivity tenantActivity,
      CustomerCodeSequence codes,
      CustomerIdGenerator customerIds,
      EventIdGenerator eventIds,
      ClockProvider clock,
      DomainEventPublisher events
  ) {
    this.customers = Objects.requireNonNull(customers);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
    this.codes = Objects.requireNonNull(codes);
    this.customerIds = Objects.requireNonNull(customerIds);
    this.eventIds = Objects.requireNonNull(eventIds);
    this.clock = Objects.requireNonNull(clock);
    this.events = Objects.requireNonNull(events);
  }

  public CustomerResult handle(CreateCustomerCommand command) {
    // Values first (422), then the organization, then uniqueness (409).
    CustomerCode entered = CustomerCode.entered(command.code());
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
    if (entered != null) {
      check(new CustomerCodeMustBeUniqueRule(
          customers.existsByCode(command.tenantId(), entered)));
    }
    if (details.phone() != null) {
      check(new CustomerPhoneMustBeUniqueRule(
          customers.existsByPhone(command.tenantId(), details.phone())));
    }
    // Last: a refused creation takes no number.
    CustomerCode code = entered != null ? entered
        : CustomerCode.generated(codes.next(command.tenantId()));

    Customer customer = Customer.create(customerIds.generate(),
        command.tenantId(), code, details, command.actorId(),
        eventIds.generate(), clock.now());
    customers.add(customer);
    events.publish(customer.pullDomainEvents());
    return CustomerResult.from(customer);
  }

  private static void check(BusinessRule rule) {
    if (rule.isBroken()) {
      throw new BusinessRuleViolationException(rule);
    }
  }
}
