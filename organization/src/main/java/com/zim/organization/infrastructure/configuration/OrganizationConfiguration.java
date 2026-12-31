package com.zim.organization.infrastructure.configuration;

import com.zim.organization.application.handler.GetPlatformOrganizationHandler;
import com.zim.organization.application.handler.PlatformDeactivateStoreHandler;
import com.zim.organization.application.handler.PlatformReactivateStoreHandler;
import org.springframework.transaction.TransactionDefinition;
import com.zim.organization.application.handler.GetOwnOrganizationHandler;
import com.zim.organization.application.handler.PlatformOrganizationAction;
import com.zim.organization.application.handler.PlatformSuspendOrganizationHandler;
import com.zim.organization.application.handler.PlatformReinstateOrganizationHandler;
import com.zim.organization.application.handler.PlatformRejectOrganizationHandler;
import com.zim.organization.application.port.OwnerContactLookup;
import com.zim.organization.application.port.PlatformAuditTrail;
import com.zim.organization.infrastructure.persistence.adapteur.PlatformAuditTrailAdapter;
import com.zim.organization.application.handler.ActivateOrganizationHandler;
import com.zim.organization.application.handler.AddStoreHandler;
import com.zim.organization.application.handler.ChangeHeadquartersHandler;
import com.zim.organization.application.handler.CloseOrganizationHandler;
import com.zim.organization.application.handler.DeactivateStoreHandler;
import com.zim.organization.application.handler.CheckTenantCanManageUsersHandler;
import com.zim.organization.application.handler.FindTenantStoresHandler;
import com.zim.organization.application.handler.ListPlatformOrganizationsHandler;
import com.zim.organization.application.port.TenantStatusReader;
import com.zim.organization.infrastructure.persistence.adapteur.TenantStatusReaderAdapter;
import com.zim.organization.application.handler.PlatformActivateOrganizationHandler;
import com.zim.organization.application.port.PlatformOrganizationReader;
import com.zim.organization.infrastructure.persistence.adapteur.PlatformOrganizationReaderAdapter;
import com.zim.organization.application.handler.RegisterOrganizationHandler;
import com.zim.organization.application.port.ClockProvider;
import com.zim.organization.application.port.DomainEventPublisher;
import com.zim.organization.application.port.EventIdGenerator;
import com.zim.organization.application.port.OrganizationIdGenerator;
import com.zim.organization.application.port.OwnerRegistrar;
import com.zim.organization.application.port.StoreIdGenerator;
import com.zim.organization.application.port.TenantStoreReader;
import com.zim.organization.application.port.TenantIdGenerator;
import com.zim.organization.domain.repository.OrganizationRepository;
import com.zim.organization.domain.valueobject.OrganizationId;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.organization.infrastructure.event.SpringDomainEventPublisher;
import com.zim.organization.infrastructure.persistence.adapteur.OrganizationRepositoryAdapter;
import com.zim.organization.infrastructure.persistence.adapteur.TenantStoreReaderAdapter;
import com.zim.organization.infrastructure.persistence.mapper.OrganizationPersistenceMapper;
import com.zim.organization.infrastructure.persistence.repository.SpringDataOrganizationRepository;
import com.zim.organization.infrastructure.persistence.repository.SpringDataStoreRepository;
import jakarta.persistence.EntityManager;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.interceptor.DefaultTransactionAttribute;
import org.springframework.transaction.interceptor.NameMatchTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.time.Instant;
import java.util.UUID;

@Configuration
public class OrganizationConfiguration {

  @Bean
  OrganizationPersistenceMapper organizationPersistenceMapper() {
    return new OrganizationPersistenceMapper();
  }

  @Bean
  OrganizationRepository organizationRepository(
      SpringDataOrganizationRepository springDataRepository,
      OrganizationPersistenceMapper mapper,
      EntityManager entityManager
  ) {
    return new OrganizationRepositoryAdapter(
        springDataRepository,
        mapper,
        entityManager
    );
  }

  @Bean
  OrganizationIdGenerator organizationIdGenerator() {
    return () ->
        new OrganizationId(
            UUID.randomUUID()
        );
  }

  @Bean
  TenantIdGenerator tenantIdGenerator() {
    return () ->
        new TenantId(
            UUID.randomUUID()
        );
  }

  @Bean
  StoreIdGenerator storeIdGenerator() {
    return () ->
        new StoreId(
            UUID.randomUUID()
        );
  }

  @Bean
  EventIdGenerator eventIdGenerator() {
    return UUID::randomUUID;
  }

  @Bean
  ClockProvider clockProvider() {
    return Instant::now;
  }

  @Bean
  DomainEventPublisher domainEventPublisher(
      ApplicationEventPublisher applicationEventPublisher
  ) {
    return new SpringDomainEventPublisher(
        applicationEventPublisher
    );
  }

  @Bean
  RegisterOrganizationHandler registerOrganizationHandler(
      OrganizationRepository organizationRepository,
      OrganizationIdGenerator organizationIdGenerator,
      TenantIdGenerator tenantIdGenerator,
      StoreIdGenerator storeIdGenerator,
      EventIdGenerator eventIdGenerator,
      ClockProvider clockProvider,
      DomainEventPublisher domainEventPublisher,
      OwnerRegistrar ownerRegistrar,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new RegisterOrganizationHandler(
            organizationRepository,
            organizationIdGenerator,
            tenantIdGenerator,
            storeIdGenerator,
            eventIdGenerator,
            clockProvider,
            domainEventPublisher,
            ownerRegistrar
        ),
        transactionManager
    );
  }

  @Bean
  ActivateOrganizationHandler activateOrganizationHandler(
      OrganizationRepository organizationRepository,
      EventIdGenerator eventIdGenerator,
      ClockProvider clockProvider,
      DomainEventPublisher domainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new ActivateOrganizationHandler(
            organizationRepository,
            eventIdGenerator,
            clockProvider,
            domainEventPublisher
        ),
        transactionManager
    );
  }

  @Bean
  PlatformOrganizationReader platformOrganizationReader(
      SpringDataOrganizationRepository repository
  ) {
    return new PlatformOrganizationReaderAdapter(repository);
  }

  /** One transaction for the activation and its trace. */
  @Bean
  PlatformActivateOrganizationHandler platformActivateOrganizationHandler(
      PlatformOrganizationReader platformOrganizationReader,
      ActivateOrganizationHandler activateOrganizationHandler,
      PlatformAuditTrail platformAuditTrail,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new PlatformActivateOrganizationHandler(
            platformOrganizationReader,
            activateOrganizationHandler,
            platformAuditTrail
        ),
        transactionManager
    );
  }

  @Bean
  ListPlatformOrganizationsHandler listPlatformOrganizationsHandler(
      PlatformOrganizationReader platformOrganizationReader,
      OwnerContactLookup ownerContactLookup,
      PlatformTransactionManager transactionManager
  ) {
    // Page and totals from one snapshot: read committed would not give it.
    DefaultTransactionAttribute snapshot = new DefaultTransactionAttribute();
    snapshot.setReadOnly(true);
    snapshot.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    return transactional(
        new ListPlatformOrganizationsHandler(
            platformOrganizationReader, ownerContactLookup),
        transactionManager,
        snapshot);
  }

  @Bean
  TenantStatusReader tenantStatusReader(
      SpringDataOrganizationRepository repository
  ) {
    return new TenantStatusReaderAdapter(repository);
  }

  @Bean
  CheckTenantCanManageUsersHandler checkTenantCanManageUsersHandler(
      TenantStatusReader tenantStatusReader,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new CheckTenantCanManageUsersHandler(tenantStatusReader),
        transactionManager
    );
  }

  @Bean
  GetPlatformOrganizationHandler getPlatformOrganizationHandler(
      PlatformOrganizationReader platformOrganizationReader,
      OrganizationRepository organizationRepository,
      OwnerContactLookup ownerContactLookup,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new GetPlatformOrganizationHandler(
            platformOrganizationReader,
            organizationRepository,
            ownerContactLookup
        ),
        transactionManager
    );
  }

  @Bean
  PlatformDeactivateStoreHandler platformDeactivateStoreHandler(
      PlatformOrganizationAction action,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new PlatformDeactivateStoreHandler(action), transactionManager);
  }

  @Bean
  PlatformReactivateStoreHandler platformReactivateStoreHandler(
      PlatformOrganizationAction action,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new PlatformReactivateStoreHandler(action), transactionManager);
  }

  @Bean
  GetOwnOrganizationHandler getOwnOrganizationHandler(
      OrganizationRepository organizationRepository,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new GetOwnOrganizationHandler(organizationRepository),
        transactionManager
    );
  }

  @Bean
  PlatformAuditTrail platformAuditTrail(EntityManager entityManager) {
    return new PlatformAuditTrailAdapter(entityManager);
  }

  @Bean
  PlatformOrganizationAction platformOrganizationAction(
      PlatformOrganizationReader platformOrganizationReader,
      OrganizationRepository organizationRepository,
      EventIdGenerator eventIdGenerator,
      ClockProvider clockProvider,
      DomainEventPublisher domainEventPublisher,
      PlatformAuditTrail platformAuditTrail
  ) {
    return new PlatformOrganizationAction(
        platformOrganizationReader,
        organizationRepository,
        eventIdGenerator,
        clockProvider,
        domainEventPublisher,
        platformAuditTrail
    );
  }

  @Bean
  PlatformSuspendOrganizationHandler platformSuspendOrganizationHandler(
      PlatformOrganizationAction action,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new PlatformSuspendOrganizationHandler(action), transactionManager);
  }

  @Bean
  PlatformReinstateOrganizationHandler platformReinstateOrganizationHandler(
      PlatformOrganizationAction action,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new PlatformReinstateOrganizationHandler(action), transactionManager);
  }

  @Bean
  PlatformRejectOrganizationHandler platformRejectOrganizationHandler(
      PlatformOrganizationAction action,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new PlatformRejectOrganizationHandler(action), transactionManager);
  }

  @Bean
  AddStoreHandler addStoreHandler(
      OrganizationRepository organizationRepository,
      StoreIdGenerator storeIdGenerator,
      EventIdGenerator eventIdGenerator,
      ClockProvider clockProvider,
      DomainEventPublisher domainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new AddStoreHandler(
            organizationRepository,
            storeIdGenerator,
            eventIdGenerator,
            clockProvider,
            domainEventPublisher
        ),
        transactionManager
    );
  }

  @Bean
  ChangeHeadquartersHandler changeHeadquartersHandler(
      OrganizationRepository organizationRepository,
      EventIdGenerator eventIdGenerator,
      ClockProvider clockProvider,
      DomainEventPublisher domainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new ChangeHeadquartersHandler(
            organizationRepository,
            eventIdGenerator,
            clockProvider,
            domainEventPublisher
        ),
        transactionManager
    );
  }

  @Bean
  DeactivateStoreHandler deactivateStoreHandler(
      OrganizationRepository organizationRepository,
      EventIdGenerator eventIdGenerator,
      ClockProvider clockProvider,
      DomainEventPublisher domainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new DeactivateStoreHandler(
            organizationRepository,
            eventIdGenerator,
            clockProvider,
            domainEventPublisher
        ),
        transactionManager
    );
  }

  @Bean
  CloseOrganizationHandler closeOrganizationHandler(
      OrganizationRepository organizationRepository,
      EventIdGenerator eventIdGenerator,
      ClockProvider clockProvider,
      DomainEventPublisher domainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new CloseOrganizationHandler(
            organizationRepository,
            eventIdGenerator,
            clockProvider,
            domainEventPublisher
        ),
        transactionManager
    );
  }

  @Bean
  TenantStoreReader tenantStoreReader(SpringDataStoreRepository repository) {
    return new TenantStoreReaderAdapter(repository);
  }

  @Bean
  FindTenantStoresHandler findTenantStoresHandler(
      TenantStoreReader tenantStoreReader,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new FindTenantStoresHandler(tenantStoreReader),
        transactionManager
    );
  }

  /**
   * Wraps a command handler so each {@code handle(..)} call runs in one
   * transaction: load, modify, save and event publication all commit or
   * roll back together. This keeps Spring out of the application layer.
   */
  private static <T> T transactional(
      T handler,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        handler, transactionManager, new DefaultTransactionAttribute());
  }

  private static <T> T transactional(
      T handler,
      PlatformTransactionManager transactionManager,
      DefaultTransactionAttribute attribute
  ) {
    NameMatchTransactionAttributeSource attributes =
        new NameMatchTransactionAttributeSource();
    attributes.addTransactionalMethod(
        "handle",
        attribute
    );

    ProxyFactory proxyFactory = new ProxyFactory(handler);
    proxyFactory.setProxyTargetClass(true);
    proxyFactory.addAdvice(
        new TransactionInterceptor(transactionManager, attributes)
    );

    @SuppressWarnings("unchecked")
    T proxy = (T) proxyFactory.getProxy(
        handler.getClass().getClassLoader()
    );
    return proxy;
  }
}
