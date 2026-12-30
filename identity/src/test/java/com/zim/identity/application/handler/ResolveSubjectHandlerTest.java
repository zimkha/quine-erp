package com.zim.identity.application.handler;

import com.zim.identity.domain.model.StoreMembership;
import com.zim.identity.domain.model.User;
import com.zim.identity.domain.repository.UserRepository;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.StoreMembershipId;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.identity.testing.InMemoryMemberships;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResolveSubjectHandlerTest {

  private final UserRepository users = mock(UserRepository.class);
  private final InMemoryMemberships memberships = new InMemoryMemberships();
  private final ResolveSubjectHandler handler =
      new ResolveSubjectHandler(users, memberships);

  @Test
  void shouldGiveTheUserItsTenantAndStores() {
    IdentitySubject subject = new IdentitySubject("sub-1");
    TenantId tenant = TenantId.generate();
    User user = User.createOwner(
        UserId.generate(), tenant, new Email("a@b.com"), subject, Instant.now()
    );
    StoreId store = StoreId.generate();
    memberships.save(StoreMembership.attach(
        new StoreMembershipId(UUID.randomUUID()),
        user.id(), tenant, store, Instant.now()
    ));
    when(users.findBySubject(subject)).thenReturn(Optional.of(user));

    assertThat(handler.handle(subject)).hasValueSatisfying(resolved -> {
      assertThat(resolved.userId()).isEqualTo(user.id());
      assertThat(resolved.tenantId()).isEqualTo(tenant);
      assertThat(resolved.storeIds()).containsExactly(store);
    });
  }

  @Test
  void shouldGiveNothingForAnUnknownSubject() {
    when(users.findBySubject(new IdentitySubject("nobody")))
        .thenReturn(Optional.empty());

    assertThat(handler.handle(new IdentitySubject("nobody"))).isEmpty();
  }
}
