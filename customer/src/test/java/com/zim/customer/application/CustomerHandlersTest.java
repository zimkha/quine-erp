package com.zim.customer.application;

import com.zim.customer.application.command.CreateCustomerCommand;
import com.zim.customer.application.exception.CustomerNotFoundException;
import com.zim.customer.application.handler.CreateCustomerHandler;
import com.zim.customer.application.handler.GetCustomerHandler;
import com.zim.customer.application.port.TenantActivity;
import com.zim.customer.application.query.GetCustomerQuery;
import com.zim.customer.application.result.CustomerResult;
import com.zim.customer.domain.event.CustomerCreated;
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
      return stored.stream()
          .filter(c -> c.tenantId().equals(owner) && c.id().equals(id))
          .findFirst();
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

  private CreateCustomerCommand command(String code, String phone) {
    return new CreateCustomerCommand(tenant, actor, code, null, "Awa Diop",
        phone, null, null, null, null, null);
  }
}
