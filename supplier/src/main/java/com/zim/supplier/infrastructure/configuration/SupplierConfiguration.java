package com.zim.supplier.infrastructure.configuration;

import com.zim.supplier.application.handler.CreateSupplierHandler;
import com.zim.supplier.application.handler.GetSupplierHandler;
import com.zim.supplier.application.handler.ListSuppliersHandler;
import com.zim.supplier.application.port.ClockProvider;
import com.zim.supplier.application.port.SupplierCodeSequence;
import com.zim.supplier.application.port.SupplierIdGenerator;
import com.zim.supplier.application.port.SupplierReader;
import com.zim.supplier.application.port.DomainEventPublisher;
import com.zim.supplier.application.port.EventIdGenerator;
import com.zim.supplier.application.port.TenantActivity;
import com.zim.supplier.domain.repository.SupplierRepository;
import com.zim.supplier.domain.valueobject.SupplierId;
import com.zim.supplier.infrastructure.event.SpringDomainEventPublisher;
import com.zim.supplier.infrastructure.persistence.adapteur.SupplierCodeSequenceAdapter;
import com.zim.supplier.infrastructure.persistence.adapteur.SupplierReaderAdapter;
import com.zim.supplier.infrastructure.persistence.adapteur.SupplierRepositoryAdapter;
import com.zim.supplier.infrastructure.persistence.mapper.SupplierPersistenceMapper;
import com.zim.supplier.infrastructure.persistence.repository.SpringDataSupplierRepository;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.DefaultTransactionAttribute;
import org.springframework.transaction.interceptor.NameMatchTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * The supplier module's beans. {@link TenantActivity} has no default here: the
 * application must supply it.
 */
@Configuration
public class SupplierConfiguration {

  @Bean
  SupplierPersistenceMapper supplierPersistenceMapper() {
    return new SupplierPersistenceMapper();
  }

  @Bean
  SupplierRepository supplierRepository(
      SpringDataSupplierRepository repository, SupplierPersistenceMapper mapper
  ) {
    return new SupplierRepositoryAdapter(repository, mapper);
  }

  @Bean
  SupplierReader supplierReader(
      SpringDataSupplierRepository repository, SupplierPersistenceMapper mapper
  ) {
    return new SupplierReaderAdapter(repository, mapper);
  }

  @Bean
  SupplierCodeSequence supplierCodeSequence(JdbcTemplate jdbcTemplate) {
    return new SupplierCodeSequenceAdapter(jdbcTemplate);
  }

  @Bean
  SupplierIdGenerator supplierIdGenerator() {
    return () -> new SupplierId(UUID.randomUUID());
  }

  @Bean
  EventIdGenerator supplierEventIdGenerator() {
    return UUID::randomUUID;
  }

  /** Microseconds, as stored: a re-read supplier has the same date. */
  @Bean
  ClockProvider supplierClockProvider() {
    return () -> Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  @Bean
  DomainEventPublisher supplierDomainEventPublisher(
      ApplicationEventPublisher publisher
  ) {
    return new SpringDomainEventPublisher(publisher);
  }

  @Bean
  CreateSupplierHandler createSupplierHandler(
      SupplierRepository supplierRepository,
      TenantActivity supplierTenantActivity,
      SupplierCodeSequence supplierCodeSequence,
      SupplierIdGenerator supplierIdGenerator,
      EventIdGenerator supplierEventIdGenerator,
      ClockProvider supplierClockProvider,
      DomainEventPublisher supplierDomainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    // The counter's upsert relies on read committed.
    DefaultTransactionAttribute committed = new DefaultTransactionAttribute();
    committed.setIsolationLevel(
        TransactionDefinition.ISOLATION_READ_COMMITTED);
    return transactional(
        new CreateSupplierHandler(supplierRepository, supplierTenantActivity,
            supplierCodeSequence, supplierIdGenerator,
            supplierEventIdGenerator, supplierClockProvider,
            supplierDomainEventPublisher),
        transactionManager,
        committed);
  }

  @Bean
  GetSupplierHandler getSupplierHandler(
      SupplierRepository supplierRepository,
      TenantActivity supplierTenantActivity,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new GetSupplierHandler(supplierRepository, supplierTenantActivity),
        transactionManager);
  }

  @Bean
  ListSuppliersHandler listSuppliersHandler(
      SupplierReader supplierReader,
      TenantActivity supplierTenantActivity,
      PlatformTransactionManager transactionManager
  ) {
    // One snapshot, so that the page and the total agree.
    DefaultTransactionAttribute snapshot = new DefaultTransactionAttribute();
    snapshot.setReadOnly(true);
    snapshot.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    return transactional(
        new ListSuppliersHandler(supplierReader, supplierTenantActivity),
        transactionManager,
        snapshot);
  }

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
