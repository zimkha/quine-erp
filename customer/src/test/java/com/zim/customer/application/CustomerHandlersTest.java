package com.zim.customer.application;

import com.zim.customer.application.command.CreateCustomerCommand;
import com.zim.customer.application.command.DeactivateCustomerCommand;
import com.zim.customer.application.command.ReactivateCustomerCommand;
import com.zim.customer.application.command.UpdateCustomerCommand;
import com.zim.customer.application.exception.CustomerNotFoundException;
import com.zim.customer.application.handler.CreateCustomerHandler;
import com.zim.customer.application.handler.DeactivateCustomerHandler;
import com.zim.customer.application.handler.GetCustomerHandler;
import com.zim.customer.application.handler.ReactivateCustomerHandler;
import com.zim.customer.application.handler.UpdateCustomerHandler;
import com.zim.customer.application.port.TenantActivity;
import com.zim.customer.application.query.GetCustomerQuery;
import com.zim.customer.application.result.CustomerResult;
import com.zim.customer.domain.event.CustomerCreated;
import com.zim.customer.domain.event.CustomerDetailsUpdated;
import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.repository.CustomerRepository;
import com.zim.customer.domain.valueobject.CustomerCode;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.customer.domain.valueobject.PhoneNumber;
import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.DomainEvent;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerHandlersTest {

  private static final Instant NOW = Instant.parse("2027-01-02T10:00:00Z");

  private final TenantId tenant = TenantId.generate();
  private final ActorId actor = new ActorId(UUID.randomUUID());
  private final List<Customer> stored = new ArrayList<>();
  private final List<DomainEvent> events = new ArrayList<>();
  private long numbers;
  private boolean active = true;

  private final CustomerRepository repository = new CustomerRepository() {
    @Override
    public void add(Customer customer) {
      stored.add(customer);
    }

    @Override
    public Optional<Customer> findById(TenantId owner, CustomerId id) {
      // A copy, as a database read is: a refused change leaves no mark.
      return stored.stream()
          .filter(c -> c.tenantId().equals(owner) && c.id().equals(id))
          .findFirst()
          .map(c -> copy(c, c.version()));
    }

    @Override
    public Customer update(Customer customer) {
      Customer saved = copy(customer, customer.version() + 1);
      stored.replaceAll(c -> c.id().equals(saved.id()) ? saved : c);
      return saved;
    }

    @Override
    public boolean existsByPhoneOnAnotherCustomer(
        TenantId owner, PhoneNumber phone, CustomerId id
    ) {
      return stored.stream().anyMatch(c -> c.tenantId().equals(owner)
          && !c.id().equals(id) && phone.equals(c.details().phone()));
    }

    @Override
    public boolean existsByCode(TenantId owner, CustomerCode code) {
      return stored.stream()
          .anyMatch(c -> c.tenantId().equals(owner) && c.code().equals(code));
    }

    @Override
    public boolean existsByPhone(TenantId owner, PhoneNumber phone) {
      return stored.stream().anyMatch(c -> c.tenantId().equals(owner)
          && phone.equals(c.details().phone()));
    }
  };

  private final TenantActivity activity = asked -> {
    if (!active) {
      throw new IllegalStateException("inactive");
    }
  };

  private final CreateCustomerHandler create = new CreateCustomerHandler(
      repository, activity, asked -> ++numbers,
      () -> new CustomerId(UUID.randomUUID()), UUID::randomUUID,
      () -> Instant.parse("2027-01-01T10:00:00Z"), events::addAll);

  @Test
  void shouldCreateWithAGeneratedCodeTheAuthorAndAnEventWithoutPersonalData() {
    CustomerResult first = create.handle(command(null, "+221771234567"));

    assertThat(first.code()).isEqualTo("CLI-000001");
    assertThat(first.type()).isEqualTo("INDIVIDUAL");
    assertThat(first.status()).isEqualTo("ACTIVE");
    assertThat(stored.get(0).createdBy()).isEqualTo(actor);
    assertThat(events).singleElement().isInstanceOf(CustomerCreated.class);
    assertThat(events.get(0).toString())
        .doesNotContain("Awa", "771234567");
    assertThat(command(null, "+221771234567").toString())
        .doesNotContain("Awa", "771234567");
  }

  @Test
  void shouldKeepAnEnteredCodeWithoutTakingANumber() {
    assertThat(create.handle(command("gros-1", null)).code())
        .isEqualTo("GROS-1");
    assertThat(numbers).isZero();
  }

  @Test
  void shouldRefuseInOrderAndTakeNoNumber() {
    create.handle(command("A", "+221771234567"));
    active = false;
    // Values before the organization, the organization before uniqueness.
    assertThatThrownBy(() -> create.handle(command("A", "77")))
        .extracting("code").isEqualTo("INVALID_PHONE");
    assertThatThrownBy(() -> create.handle(command("A", "+221771234567")))
        .hasMessage("inactive");
    active = true;
    assertThatThrownBy(() -> create.handle(command("a", "+221771234567")))
        .extracting("code").isEqualTo("CUSTOMER_CODE_ALREADY_EXISTS");
    assertThatThrownBy(() -> create.handle(command(null, "00221771234567")))
        .extracting("code").isEqualTo("CUSTOMER_PHONE_ALREADY_EXISTS");
    assertThat(numbers).isZero();
    assertThat(stored).hasSize(1);
  }

  @Test
  void shouldAnswerNotFoundBeforeTheOrganizationState() {
    CustomerResult created = create.handle(command(null, null));
    var get = new GetCustomerHandler(repository, activity);
    active = false;

    assertThatThrownBy(() -> get.handle(
        new GetCustomerQuery(TenantId.generate(), created.customerId())))
        .isInstanceOf(CustomerNotFoundException.class);
    assertThatThrownBy(() -> get.handle(
        new GetCustomerQuery(tenant, created.customerId())))
        .hasMessage("inactive");
  }

  @Test
  void shouldUpdateAndRecordWhoChangedItWithoutPersonalDataInTheEvent() {
    UUID id = create.handle(command(null, "+221771234567")).customerId();
    events.clear();

    CustomerResult updated =
        update().handle(change(id, "COMPANY", "Awa SARL", null, 0));

    assertThat(updated.version()).isEqualTo(1);
    assertThat(updated.phone()).isNull();
    assertThat(updated.type()).isEqualTo("COMPANY");
    assertThat(stored.get(0).lastChange().by()).isEqualTo(actor);
    assertThat(events).singleElement()
        .isInstanceOf(CustomerDetailsUpdated.class);
    assertThat(events.get(0).toString()).doesNotContain("Awa");
    assertThat(change(id, "COMPANY", "Awa", "+221771234567", 0).toString())
        .doesNotContain("Awa", "771234567");
  }

  @Test
  void shouldRefuseAChangeInOrderAndWriteNothing() {
    UUID id = create.handle(command("A", "+221771234567")).customerId();
    create.handle(command("B", "+221770000000"));
    events.clear();
    var handler = update();

    active = false;
    // Ownership, then values, then the organization.
    assertThatThrownBy(() -> handler.handle(
        change(UUID.randomUUID(), "x", "", "77", 9)))
        .isInstanceOf(CustomerNotFoundException.class);
    assertThatThrownBy(() -> handler.handle(
        change(id, "", "Awa", "+221771234567", 9)))
        .extracting("code").isEqualTo("INVALID_CUSTOMER_TYPE");
    assertThatThrownBy(() -> handler.handle(
        change(id, "INDIVIDUAL", "Awa", "+221771234567", 9)))
        .hasMessage("inactive");
    active = true;
    // Then the version, the absence of change, and the phone.
    assertThatThrownBy(() -> handler.handle(
        change(id, "INDIVIDUAL", "Awa Diop", "+221771234567", 9)))
        .extracting("code").isEqualTo("CONCURRENT_MODIFICATION");
    assertThatThrownBy(() -> handler.handle(
        change(id, "INDIVIDUAL", " Awa Diop ", "00221 77 123 45 67", 0)))
        .extracting("code").isEqualTo("CUSTOMER_ALREADY_UP_TO_DATE");
    assertThatThrownBy(() -> handler.handle(
        change(id, "INDIVIDUAL", "Awa Diop", "+221770000000", 0)))
        .extracting("code").isEqualTo("CUSTOMER_PHONE_ALREADY_EXISTS");

    assertThat(events).isEmpty();
    assertThat(stored.get(0).version()).isZero();
    assertThat(stored.get(0).lastChange()).isNull();
    // Keeping its own number is no conflict, and a case change is a change.
    assertThat(handler.handle(
        change(id, "INDIVIDUAL", "AWA DIOP", "+221771234567", 0)).version())
        .isEqualTo(1);
  }

  @Test
  void shouldDeactivateAndReactivateOnceAndKeepTheRecordEditable() {
    UUID id = create.handle(command(null, null)).customerId();
    var deactivate = new DeactivateCustomerHandler(
        repository, activity, UUID::randomUUID, () -> NOW, events::addAll);
    var reactivate = new ReactivateCustomerHandler(
        repository, activity, UUID::randomUUID, () -> NOW, events::addAll);
    var off = new DeactivateCustomerCommand(tenant, actor, id);
    var on = new ReactivateCustomerCommand(tenant, actor, id);
    events.clear();

    assertThatThrownBy(() -> reactivate.handle(on))
        .extracting("code").isEqualTo("CUSTOMER_ALREADY_ACTIVE");
    assertThat(deactivate.handle(off).status()).isEqualTo("INACTIVE");
    assertThatThrownBy(() -> deactivate.handle(off))
        .extracting("code").isEqualTo("CUSTOMER_ALREADY_INACTIVE");
    CustomerResult edited =
        update().handle(change(id, "INDIVIDUAL", "Autre", null, 1));
    assertThat(edited.status()).isEqualTo("INACTIVE");
    assertThat(reactivate.handle(on).version()).isEqualTo(3);
    assertThat(events).extracting(DomainEvent::eventType).containsExactly(
        "customer.customer-deactivated.v1",
        "customer.customer-details-updated.v1",
        "customer.customer-reactivated.v1");
    assertThatThrownBy(() -> deactivate.handle(
        new DeactivateCustomerCommand(TenantId.generate(), actor, id)))
        .isInstanceOf(CustomerNotFoundException.class);
  }

  private UpdateCustomerHandler update() {
    return new UpdateCustomerHandler(
        repository, activity, UUID::randomUUID, () -> NOW, events::addAll);
  }

  private UpdateCustomerCommand change(
      UUID id, String type, String name, String phone, long version
  ) {
    return new UpdateCustomerCommand(tenant, actor, id, type, name, phone,
        null, null, null, null, null, version);
  }

  private static Customer copy(Customer c, long version) {
    return Customer.reconstitute(c.id(), c.tenantId(), c.code(), c.details(),
        c.status(), c.createdAt(), c.createdBy(), c.lastChange(), version);
  }

  private CreateCustomerCommand command(String code, String phone) {
    return new CreateCustomerCommand(tenant, actor, code, null, "Awa Diop",
        phone, null, null, null, null, null);
  }
}
