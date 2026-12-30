package com.zim.identity.infrastructure.persistence;

import com.zim.identity.domain.model.StoreMembership;
import com.zim.identity.domain.valueobject.StoreMembershipId;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.identity.infrastructure.persistence.adapteur.StoreMembershipRepositoryAdapter;
import com.zim.identity.infrastructure.persistence.mapper.StoreMembershipPersistenceMapper;
import com.zim.identity.infrastructure.persistence.repository.SpringDataStoreMembershipRepository;
import com.zim.identity.infrastructure.persistence.support.PostgresIntegrationTest;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StoreMembershipRepositoryAdapterIT extends PostgresIntegrationTest {

  private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");

  @Autowired
  SpringDataStoreMembershipRepository springDataRepository;

  @Autowired
  JdbcTemplate jdbcTemplate;

  private StoreMembershipRepositoryAdapter adapter;
  private TenantId tenant;
  private UserId user;

  @BeforeEach
  void setUp() {
    adapter = new StoreMembershipRepositoryAdapter(
        springDataRepository, new StoreMembershipPersistenceMapper()
    );
    tenant = TenantId.generate();
    user = UserId.generate();
    jdbcTemplate.update(
        "INSERT INTO identity.users "
            + "(id, tenant_id, email, identity_subject, role, created_at) "
            + "VALUES (?, ?, ?, ?, 'STAFF', now())",
        user.value(), tenant.value(), "u-" + user + "@example.com",
        user.value().toString()
    );
  }

  @Test
  void shouldSaveAndReadAMembershipWithinItsTenantOnly() {
    StoreId store = StoreId.generate();
    adapter.save(membership(tenant, store));

    assertThat(adapter.exists(tenant, user, store)).isTrue();
    assertThat(adapter.findAllByUser(tenant, user))
        .singleElement()
        .satisfies(found -> {
          assertThat(found.storeId()).isEqualTo(store);
          assertThat(found.attachedAt()).isEqualTo(NOW);
        });
    assertThat(adapter.exists(TenantId.generate(), user, store)).isFalse();
    assertThat(adapter.findAllByUser(TenantId.generate(), user)).isEmpty();
  }

  @Test
  void shouldReportADuplicateAsTheBusinessRule() {
    StoreId store = StoreId.generate();
    adapter.save(membership(tenant, store));

    assertThatThrownBy(() -> adapter.save(membership(tenant, store)))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code")
        .isEqualTo("USER_ALREADY_ATTACHED_TO_STORE");
  }

  /** Even outside the domain, a membership cannot cross tenants. */
  @Test
  void shouldRejectATenantDifferentFromTheUsers() {
    assertThatThrownBy(() -> adapter.save(
        membership(TenantId.generate(), StoreId.generate())
    ))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("fk_store_memberships_user_tenant");
  }

  private StoreMembership membership(TenantId tenantId, StoreId store) {
    return StoreMembership.attach(
        new StoreMembershipId(UUID.randomUUID()), user, tenantId, store, NOW
    );
  }
}
