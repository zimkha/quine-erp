package com.zim.supplier.application;

import com.zim.supplier.application.command.CreateSupplierCommand;
import com.zim.supplier.application.exception.SupplierNotFoundException;
import com.zim.supplier.application.handler.CreateSupplierHandler;
import com.zim.supplier.application.handler.GetSupplierHandler;
import com.zim.supplier.application.port.TenantActivity;
import com.zim.supplier.application.query.GetSupplierQuery;
import com.zim.supplier.application.result.SupplierResult;
import com.zim.supplier.domain.event.SupplierCreated;
import com.zim.supplier.domain.model.Supplier;
import com.zim.supplier.domain.repository.SupplierRepository;
import com.zim.supplier.domain.valueobject.SupplierCode;
import com.zim.supplier.domain.valueobject.SupplierId;
import com.zim.shared.value.PhoneNumber;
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

class SupplierHandlersTest {

  private final TenantId tenant = TenantId.generate();
  private final ActorId actor = new ActorId(UUID.randomUUID());
  private final List<Supplier> stored = new ArrayList<>();
  private final List<DomainEvent> events = new ArrayList<>();
  private long numbers;
  private boolean active = true;

  private final SupplierRepository repository = new SupplierRepository() {
    @Override
    public void add(Supplier supplier) {
      stored.add(supplier);
    }

    @Override
    public Optional<Supplier> findById(TenantId owner, SupplierId id) {
      return stored.stream()
          .filter(c -> c.tenantId().equals(owner) && c.id().equals(id))
          .findFirst();
    }

    @Override
    public boolean existsByCode(TenantId owner, SupplierCode code) {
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

  private final CreateSupplierHandler create = new CreateSupplierHandler(
      repository, activity, asked -> ++numbers,
      () -> new SupplierId(UUID.randomUUID()), UUID::randomUUID,
      () -> Instant.parse("2027-01-01T10:00:00Z"), events::addAll);

  @Test
  void shouldCreateWithAGeneratedCodeTheAuthorAndAnEventWithoutPersonalData() {
    SupplierResult first = create.handle(command(null, "+221771234567"));

    assertThat(first.code()).isEqualTo("FOU-000001");
    assertThat(first.status()).isEqualTo("ACTIVE");
    assertThat(stored.get(0).createdBy()).isEqualTo(actor);
    assertThat(events).singleElement().isInstanceOf(SupplierCreated.class);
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
        .extracting("code").isEqualTo("SUPPLIER_CODE_ALREADY_EXISTS");
    assertThatThrownBy(() -> create.handle(command(null, "00221771234567")))
        .extracting("code").isEqualTo("SUPPLIER_PHONE_ALREADY_EXISTS");
    assertThat(numbers).isZero();
    assertThat(stored).hasSize(1);
  }

  @Test
  void shouldAnswerNotFoundBeforeTheOrganizationState() {
    SupplierResult created = create.handle(command(null, null));
    var get = new GetSupplierHandler(repository, activity);
    active = false;

    assertThatThrownBy(() -> get.handle(
        new GetSupplierQuery(TenantId.generate(), created.supplierId())))
        .isInstanceOf(SupplierNotFoundException.class);
    assertThatThrownBy(() -> get.handle(
        new GetSupplierQuery(tenant, created.supplierId())))
        .hasMessage("inactive");
  }

  private CreateSupplierCommand command(String code, String phone) {
    return new CreateSupplierCommand(tenant, actor, code, "Awa Diop",
        phone, null, null, null, null, null, null, null);
  }
}
