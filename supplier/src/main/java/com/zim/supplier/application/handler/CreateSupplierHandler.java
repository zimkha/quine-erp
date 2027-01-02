package com.zim.supplier.application.handler;

import com.zim.supplier.application.command.CreateSupplierCommand;
import com.zim.supplier.application.port.ClockProvider;
import com.zim.supplier.application.port.SupplierCodeSequence;
import com.zim.supplier.application.port.SupplierIdGenerator;
import com.zim.supplier.application.port.DomainEventPublisher;
import com.zim.supplier.application.port.EventIdGenerator;
import com.zim.supplier.application.port.TenantActivity;
import com.zim.supplier.application.result.SupplierResult;
import com.zim.supplier.domain.model.Supplier;
import com.zim.supplier.domain.model.SupplierDetails;
import com.zim.supplier.domain.repository.SupplierRepository;
import com.zim.supplier.domain.rule.SupplierCodeMustBeUniqueRule;
import com.zim.supplier.domain.rule.SupplierPhoneMustBeUniqueRule;
import com.zim.supplier.domain.valueobject.Address;
import com.zim.supplier.domain.valueobject.City;
import com.zim.supplier.domain.valueobject.Country;
import com.zim.supplier.domain.valueobject.PaymentTerm;
import com.zim.supplier.domain.valueobject.SupplierCode;
import com.zim.supplier.domain.valueobject.SupplierName;
import com.zim.supplier.domain.valueobject.SupplierNote;
import com.zim.shared.value.EmailAddress;
import com.zim.shared.value.PhoneNumber;
import com.zim.supplier.domain.valueobject.TaxIdentifier;
import com.zim.shared.domain.BusinessRule;
import com.zim.shared.domain.BusinessRuleViolationException;

import java.util.Objects;

public class CreateSupplierHandler {

  private final SupplierRepository suppliers;
  private final TenantActivity tenantActivity;
  private final SupplierCodeSequence codes;
  private final SupplierIdGenerator supplierIds;
  private final EventIdGenerator eventIds;
  private final ClockProvider clock;
  private final DomainEventPublisher events;

  public CreateSupplierHandler(
      SupplierRepository suppliers,
      TenantActivity tenantActivity,
      SupplierCodeSequence codes,
      SupplierIdGenerator supplierIds,
      EventIdGenerator eventIds,
      ClockProvider clock,
      DomainEventPublisher events
  ) {
    this.suppliers = Objects.requireNonNull(suppliers);
    this.tenantActivity = Objects.requireNonNull(tenantActivity);
    this.codes = Objects.requireNonNull(codes);
    this.supplierIds = Objects.requireNonNull(supplierIds);
    this.eventIds = Objects.requireNonNull(eventIds);
    this.clock = Objects.requireNonNull(clock);
    this.events = Objects.requireNonNull(events);
  }

  public SupplierResult handle(CreateSupplierCommand command) {
    // Values first (422), then the organization, then uniqueness (409).
    SupplierCode entered = SupplierCode.entered(command.code());
    SupplierDetails details = new SupplierDetails(
        new SupplierName(command.name()),
        PhoneNumber.ofNullable(command.phone()),
        EmailAddress.ofNullable(command.email()),
        Address.ofNullable(command.address()),
        City.ofNullable(command.city()),
        Country.ofNullable(command.country()),
        TaxIdentifier.ofNullable(command.taxIdentifier()),
        PaymentTerm.ofNullable(command.paymentTermDays()),
        SupplierNote.ofNullable(command.note()));

    tenantActivity.requireActive(command.tenantId());
    if (entered != null) {
      check(new SupplierCodeMustBeUniqueRule(
          suppliers.existsByCode(command.tenantId(), entered)));
    }
    if (details.phone() != null) {
      check(new SupplierPhoneMustBeUniqueRule(
          suppliers.existsByPhone(command.tenantId(), details.phone())));
    }
    // Last: a refused creation takes no number.
    SupplierCode code = entered != null ? entered
        : SupplierCode.generated(codes.next(command.tenantId()));

    Supplier supplier = Supplier.create(supplierIds.generate(),
        command.tenantId(), code, details, command.actorId(),
        eventIds.generate(), clock.now());
    suppliers.add(supplier);
    events.publish(supplier.pullDomainEvents());
    return SupplierResult.from(supplier);
  }

  private static void check(BusinessRule rule) {
    if (rule.isBroken()) {
      throw new BusinessRuleViolationException(rule);
    }
  }
}
