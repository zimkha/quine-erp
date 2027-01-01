package com.zim.customer.domain;

import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.model.CustomerDetails;
import com.zim.customer.domain.model.CustomerStatus;
import com.zim.customer.domain.model.CustomerType;
import com.zim.customer.domain.valueobject.City;
import com.zim.customer.domain.valueobject.CustomerCode;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.customer.domain.valueobject.CustomerName;
import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerTest {

  private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");
  private final ActorId actor = new ActorId(UUID.randomUUID());
  private final Customer customer = Customer.create(
      new CustomerId(UUID.randomUUID()), TenantId.generate(),
      new CustomerCode("A"), details("Émile", "Thiès"), actor,
      UUID.randomUUID(), NOW);

  @Test
  void shouldLeaveTheCustomerUntouchedWhenAChangeIsRefused() {
    customer.pullDomainEvents();

    assertThatThrownBy(() -> customer.changeDetails(
        1, details("Autre", null), actor, UUID.randomUUID(), NOW))
        .extracting("code").isEqualTo("CONCURRENT_MODIFICATION");
    assertThatThrownBy(() -> customer.changeDetails(
        0, details(" Émile ", "Thiès"), actor, UUID.randomUUID(), NOW))
        .extracting("code").isEqualTo("CUSTOMER_ALREADY_UP_TO_DATE");
    assertThatThrownBy(
        () -> customer.reactivate(actor, UUID.randomUUID(), NOW))
        .extracting("code").isEqualTo("CUSTOMER_ALREADY_ACTIVE");

    assertThat(customer.details()).isEqualTo(details("Émile", "Thiès"));
    assertThat(customer.status()).isEqualTo(CustomerStatus.ACTIVE);
    assertThat(customer.lastChange()).isNull();
    assertThat(customer.pullDomainEvents()).isEmpty();
  }

  @Test
  void shouldTakeACaseOrAccentChangeAsAChange() {
    customer.changeDetails(
        0, details("emile", "Thiès"), actor, UUID.randomUUID(), NOW);
    customer.changeDetails(
        0, details("emile", "Thies"), actor, UUID.randomUUID(), NOW);

    assertThat(customer.lastChange().by()).isEqualTo(actor);
    assertThat(customer.lastChange().at()).isEqualTo(NOW);
  }

  private static CustomerDetails details(String name, String city) {
    return new CustomerDetails(CustomerType.INDIVIDUAL, new CustomerName(name),
        null, null, null, City.ofNullable(city), null, null);
  }
}
