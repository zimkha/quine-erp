package com.zim.identity.infrastructure.configuration;

import com.zim.identity.application.handler.UserAccountChange;
import com.zim.identity.application.handler.DeactivateUserHandler;
import com.zim.identity.application.handler.ReactivateUserHandler;
import com.zim.identity.application.handler.ChangeUserRoleHandler;
import com.zim.identity.infrastructure.persistence.adapteur.UserAdministrationAdapter;
import com.zim.identity.application.handler.ListUsersHandler;
import com.zim.identity.infrastructure.persistence.adapteur.TenantUserReaderAdapter;
import com.zim.identity.application.handler.FindOwnerEmailsHandler;
import com.zim.identity.application.port.OwnerEmailReader;
import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.infrastructure.persistence.entity.UserEntity;
import com.zim.shared.domain.TenantId;
import java.util.stream.Collectors;
import com.zim.identity.application.port.TenantActivity;
import com.zim.identity.application.handler.CreatePlatformAdminHandler;
import com.zim.identity.application.handler.CreateUserHandler;
import com.zim.identity.application.handler.ListMyStoresHandler;
import com.zim.identity.domain.repository.PlatformAdminRepository;
import com.zim.identity.infrastructure.persistence.adapteur.PlatformAdminRepositoryAdapter;
import com.zim.identity.infrastructure.persistence.repository.SpringDataPlatformAdminRepository;
import com.zim.identity.application.handler.AttachUserToStoreHandler;
import com.zim.identity.application.handler.CreateOwnerHandler;
import com.zim.identity.application.handler.ResolveSubjectHandler;
import com.zim.identity.application.port.ClockProvider;
import com.zim.identity.application.port.IdentityProviderAccounts;
import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.application.port.StoreMembershipIdGenerator;
import com.zim.identity.application.port.UserIdGenerator;
import com.zim.identity.domain.repository.StoreMembershipRepository;
import com.zim.identity.domain.repository.UserRepository;
import com.zim.identity.domain.valueobject.StoreMembershipId;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.identity.infrastructure.persistence.adapteur.StoreMembershipRepositoryAdapter;
import com.zim.identity.infrastructure.persistence.adapteur.UserRepositoryAdapter;
import com.zim.identity.infrastructure.persistence.mapper.StoreMembershipPersistenceMapper;
import com.zim.identity.infrastructure.persistence.mapper.UserPersistenceMapper;
import com.zim.identity.infrastructure.persistence.repository.SpringDataStoreMembershipRepository;
import com.zim.identity.infrastructure.persistence.repository.SpringDataUserRepository;
import com.zim.identity.infrastructure.keycloak.KeycloakIdentityProviderAccounts;
import com.zim.identity.infrastructure.keycloak.KeycloakSettings;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.interceptor.DefaultTransactionAttribute;
import org.springframework.transaction.interceptor.NameMatchTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.time.Instant;
import java.util.UUID;

@Configuration
public class IdentityConfiguration {

  @Bean
  UserPersistenceMapper userPersistenceMapper() {
    return new UserPersistenceMapper();
  }

  @Bean
  UserRepository userRepository(
      SpringDataUserRepository springDataRepository,
      UserPersistenceMapper mapper
  ) {
    return new UserRepositoryAdapter(springDataRepository, mapper);
  }

  @Bean
  StoreMembershipRepository storeMembershipRepository(
      SpringDataStoreMembershipRepository springDataRepository
  ) {
    return new StoreMembershipRepositoryAdapter(
        springDataRepository,
        new StoreMembershipPersistenceMapper()
    );
  }

  @Bean
  StoreMembershipIdGenerator storeMembershipIdGenerator() {
    return () -> new StoreMembershipId(UUID.randomUUID());
  }

  @Bean
  IdentityProviderAccounts identityProviderAccounts(
      @Value("${quine.security.keycloak.url}") String url,
      @Value("${quine.security.keycloak.realm:quine}") String realm,
      @Value("${quine.security.keycloak.client-id:quine-provisioner}")
      String clientId,
      @Value("${quine.security.keycloak.client-secret}") String clientSecret
  ) {
    return new KeycloakIdentityProviderAccounts(
        new KeycloakSettings(url, realm, clientId, clientSecret)
    );
  }

  @Bean
  UserIdGenerator userIdGenerator() {
    return () -> new UserId(UUID.randomUUID());
  }

  @Bean
  ClockProvider identityClockProvider() {
    return Instant::now;
  }

  /**
   * Joins the caller's transaction when there is one (registration), and
   * starts its own otherwise, so a failure here rolls back the caller too.
   */
  @Bean
  CreateOwnerHandler createOwnerHandler(
      UserRepository userRepository,
      IdentityProviderAccounts identityProviderAccounts,
      UserIdGenerator userIdGenerator,
      ClockProvider identityClockProvider,
      StoreMembershipRepository storeMembershipRepository,
      StoreMembershipIdGenerator storeMembershipIdGenerator,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new CreateOwnerHandler(
            userRepository,
            identityProviderAccounts,
            userIdGenerator,
            identityClockProvider,
            storeMembershipRepository,
            storeMembershipIdGenerator
        ),
        transactionManager
    );
  }

  /** The store directory has no default: bootstrap provides the adapter. */
  @Bean
  AttachUserToStoreHandler attachUserToStoreHandler(
      SpringDataUserRepository users,
      StoreMembershipRepository storeMembershipRepository,
      StoreDirectory storeDirectory,
      StoreMembershipIdGenerator storeMembershipIdGenerator,
      ClockProvider identityClockProvider,
      TenantActivity tenantActivity,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new AttachUserToStoreHandler(
            new UserAdministrationAdapter(users),
            storeMembershipRepository,
            storeDirectory,
            storeMembershipIdGenerator,
            identityClockProvider,
            tenantActivity
        ),
        transactionManager
    );
  }

  @Bean
  ResolveSubjectHandler resolveSubjectHandler(
      UserRepository userRepository,
      StoreMembershipRepository storeMembershipRepository,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new ResolveSubjectHandler(userRepository, storeMembershipRepository),
        transactionManager
    );
  }

  @Bean
  CreateUserHandler createUserHandler(
      UserRepository userRepository,
      IdentityProviderAccounts identityProviderAccounts,
      UserIdGenerator userIdGenerator,
      ClockProvider identityClockProvider,
      StoreMembershipRepository storeMembershipRepository,
      StoreMembershipIdGenerator storeMembershipIdGenerator,
      StoreDirectory storeDirectory,
      TenantActivity tenantActivity,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new CreateUserHandler(
            userRepository,
            identityProviderAccounts,
            userIdGenerator,
            identityClockProvider,
            storeMembershipRepository,
            storeMembershipIdGenerator,
            storeDirectory,
            tenantActivity
        ),
        transactionManager
    );
  }

  @Bean
  ListMyStoresHandler listMyStoresHandler(
      StoreMembershipRepository storeMembershipRepository,
      StoreDirectory storeDirectory
  ) {
    return new ListMyStoresHandler(storeMembershipRepository, storeDirectory);
  }

  @Bean
  UserAccountChange userAccountChange(
      SpringDataUserRepository users,
      TenantActivity tenantActivity
  ) {
    return new UserAccountChange(
        new UserAdministrationAdapter(users), tenantActivity);
  }

  @Bean
  DeactivateUserHandler deactivateUserHandler(
      UserAccountChange userAccountChange,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new DeactivateUserHandler(userAccountChange), transactionManager);
  }

  @Bean
  ReactivateUserHandler reactivateUserHandler(
      UserAccountChange userAccountChange,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new ReactivateUserHandler(userAccountChange), transactionManager);
  }

  @Bean
  ChangeUserRoleHandler changeUserRoleHandler(
      UserAccountChange userAccountChange,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new ChangeUserRoleHandler(userAccountChange), transactionManager);
  }

  @Bean
  ListUsersHandler listUsersHandler(
      SpringDataUserRepository users,
      SpringDataStoreMembershipRepository memberships,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new ListUsersHandler(new TenantUserReaderAdapter(users, memberships)),
        transactionManager
    );
  }

  @Bean
  FindOwnerEmailsHandler findOwnerEmailsHandler(SpringDataUserRepository users) {
    OwnerEmailReader reader = tenantIds -> users
        .findByTenantIdInAndRole(
            tenantIds.stream().map(TenantId::value).toList(),
            Role.OWNER.name())
        .stream()
        .collect(Collectors.toMap(
            user -> new TenantId(user.getTenantId()), UserEntity::getEmail));
    return new FindOwnerEmailsHandler(reader);
  }

  @Bean
  PlatformAdminRepository platformAdminRepository(
      SpringDataPlatformAdminRepository springDataRepository
  ) {
    return new PlatformAdminRepositoryAdapter(springDataRepository);
  }

  @Bean
  CreatePlatformAdminHandler createPlatformAdminHandler(
      PlatformAdminRepository platformAdminRepository,
      ClockProvider identityClockProvider,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new CreatePlatformAdminHandler(
            platformAdminRepository, identityClockProvider),
        transactionManager
    );
  }

  private static <T> T transactional(
      T handler,
      PlatformTransactionManager transactionManager
  ) {
    NameMatchTransactionAttributeSource attributes =
        new NameMatchTransactionAttributeSource();
    attributes.addTransactionalMethod("handle", new DefaultTransactionAttribute());

    ProxyFactory proxyFactory = new ProxyFactory(handler);
    proxyFactory.setProxyTargetClass(true);
    proxyFactory.addAdvice(
        new TransactionInterceptor(transactionManager, attributes)
    );

    @SuppressWarnings("unchecked")
    T proxy = (T) proxyFactory.getProxy(handler.getClass().getClassLoader());
    return proxy;
  }
}
