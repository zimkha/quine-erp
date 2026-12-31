package com.zim.quine.store;

import com.zim.identity.application.command.AttachUserToStoreCommand;
import com.zim.identity.application.handler.AttachUserToStoreHandler;
import com.zim.identity.domain.repository.StoreMembershipRepository;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.organization.application.command.ActivateOrganizationCommand;
import com.zim.organization.application.command.AddStoreCommand;
import com.zim.organization.application.command.DeactivateStoreCommand;
import com.zim.organization.application.command.RegisterOrganizationCommand;
import com.zim.organization.application.handler.ActivateOrganizationHandler;
import com.zim.organization.application.handler.AddStoreHandler;
import com.zim.organization.application.handler.DeactivateStoreHandler;
import com.zim.organization.application.handler.RegisterOrganizationHandler;
import com.zim.organization.application.result.RegisterOrganizationResult;
import com.zim.quine.PostgresContainerSupport;
import com.zim.quine.QuineApplication;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.shared.store.StoreNotFoundException;
import com.zim.testsupport.FakeIdentityProvider;
import org.springframework.context.annotation.Import;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** T11a on the real wiring: the store check goes through organization. */
@SpringBootTest(classes = QuineApplication.class)
@Import(FakeIdentityProvider.Configuration.class)
class AttachUserToStoreIT {

  @DynamicPropertySource
  static void configurePostgres(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", PostgresContainerSupport.POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", PostgresContainerSupport.POSTGRES::getUsername);
    registry.add("spring.datasource.password", PostgresContainerSupport.POSTGRES::getPassword);
  }

  @Autowired RegisterOrganizationHandler register;
  @Autowired ActivateOrganizationHandler activate;
  @Autowired AddStoreHandler addStore;
  @Autowired DeactivateStoreHandler deactivateStore;
  @Autowired AttachUserToStoreHandler attach;
  @Autowired StoreMembershipRepository memberships;
  @Autowired JdbcTemplate jdbcTemplate;

  @Test
  void shouldAttachOnlyActiveStoresOfTheUsersOwnTenant() {
    RegisterOrganizationResult a = registerOrganization();
    RegisterOrganizationResult b = registerOrganization();
    TenantId tenant = new TenantId(a.tenantId());
    UUID owner = jdbcTemplate.queryForObject(
        "SELECT id FROM identity.users WHERE tenant_id = ?",
        UUID.class, a.tenantId()
    );
    activate.handle(
        new ActivateOrganizationCommand(tenant, a.organizationId())
    );
    UUID second = addStore(tenant, a.organizationId(), "DAKAR-01");
    UUID closed = addStore(tenant, a.organizationId(), "KAOLACK-01");
    deactivateStore.handle(
        new DeactivateStoreCommand(tenant, a.organizationId(), closed)
    );

    attach.handle(new AttachUserToStoreCommand(tenant, owner, second));

    for (UUID refused : new UUID[] {b.headquartersId(), closed, UUID.randomUUID()}) {
      assertThatThrownBy(() -> attach.handle(
          new AttachUserToStoreCommand(tenant, owner, refused)
      )).isInstanceOf(StoreNotFoundException.class);
    }
    assertThatThrownBy(() -> attach.handle(
        new AttachUserToStoreCommand(tenant, owner, second)
    ))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code")
        .isEqualTo("USER_ALREADY_ATTACHED_TO_STORE");
    assertThat(memberships.findAllByUser(tenant, new UserId(owner)))
        .extracting("storeId")
        .containsExactlyInAnyOrder(
            new StoreId(a.headquartersId()), new StoreId(second)
        );
  }

  private UUID addStore(TenantId tenant, UUID organizationId, String code) {
    return addStore.handle(
        new AddStoreCommand(tenant, organizationId, code, "Magasin " + code)
    ).storeId();
  }

  private RegisterOrganizationResult registerOrganization() {
    return register.handle(new RegisterOrganizationCommand(
        "Quincaillerie", "Quincaillerie " + UUID.randomUUID(), "XOF",
        "THIES-01", "Magasin principal",
        "owner-" + UUID.randomUUID() + "@example.com", "not-a-real-password-1"
    ));
  }
}
