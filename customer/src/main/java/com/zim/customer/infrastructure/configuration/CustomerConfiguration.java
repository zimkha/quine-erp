package com.zim.customer.infrastructure.configuration;

import com.zim.customer.application.handler.CreateCustomerHandler;
import com.zim.customer.application.handler.DeactivateCustomerHandler;
import com.zim.customer.application.handler.GetCustomerHandler;
import com.zim.customer.application.handler.ListCustomersHandler;
import com.zim.customer.application.handler.ReactivateCustomerHandler;
import com.zim.customer.application.handler.UpdateCustomerHandler;
import com.zim.customer.application.port.ClockProvider;
import com.zim.customer.application.port.CustomerCodeSequence;
import com.zim.customer.application.port.CustomerIdGenerator;
import com.zim.customer.application.port.CustomerReader;
import com.zim.customer.application.port.DomainEventPublisher;
import com.zim.customer.application.port.EventIdGenerator;
import com.zim.customer.application.port.TenantActivity;
import com.zim.customer.domain.repository.CustomerRepository;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.customer.infrastructure.event.SpringDomainEventPublisher;
import com.zim.customer.infrastructure.persistence.adapteur.CustomerCodeSequenceAdapter;
import com.zim.customer.infrastructure.persistence.adapteur.CustomerReaderAdapter;
import com.zim.customer.infrastructure.persistence.adapteur.CustomerRepositoryAdapter;
import com.zim.customer.infrastructure.persistence.mapper.CustomerPersistenceMapper;
import com.zim.customer.infrastructure.persistence.repository.SpringDataCustomerRepository;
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
 * The customer module's beans. {@link TenantActivity} has no default here: the
 * application must supply it.
 */
@Configuration
public class CustomerConfiguration {

  @Bean
  CustomerPersistenceMapper customerPersistenceMapper() {
    return new CustomerPersistenceMapper();
  }

  @Bean
  CustomerRepository customerRepository(
      SpringDataCustomerRepository repository, CustomerPersistenceMapper mapper
  ) {
    return new CustomerRepositoryAdapter(repository, mapper);
  }

  @Bean
  CustomerReader customerReader(
      SpringDataCustomerRepository repository, CustomerPersistenceMapper mapper
  ) {
    return new CustomerReaderAdapter(repository, mapper);
  }

  @Bean
  CustomerCodeSequence customerCodeSequence(JdbcTemplate jdbcTemplate) {
    return new CustomerCodeSequenceAdapter(jdbcTemplate);
  }

  @Bean
  CustomerIdGenerator customerIdGenerator() {
    return () -> new CustomerId(UUID.randomUUID());
  }

  @Bean
  EventIdGenerator customerEventIdGenerator() {
    return UUID::randomUUID;
  }

  /** Microseconds, as stored: a re-read customer has the same date. */
  @Bean
  ClockProvider customerClockProvider() {
    return () -> Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  @Bean
  DomainEventPublisher customerDomainEventPublisher(
      ApplicationEventPublisher publisher
  ) {
    return new SpringDomainEventPublisher(publisher);
  }

  @Bean
  CreateCustomerHandler createCustomerHandler(
      CustomerRepository customerRepository,
      TenantActivity customerTenantActivity,
      CustomerCodeSequence customerCodeSequence,
      CustomerIdGenerator customerIdGenerator,
      EventIdGenerator customerEventIdGenerator,
      ClockProvider customerClockProvider,
      DomainEventPublisher customerDomainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    // The counter's upsert relies on read committed.
    DefaultTransactionAttribute committed = new DefaultTransactionAttribute();
    committed.setIsolationLevel(
        TransactionDefinition.ISOLATION_READ_COMMITTED);
    return transactional(
        new CreateCustomerHandler(customerRepository, customerTenantActivity,
            customerCodeSequence, customerIdGenerator,
            customerEventIdGenerator, customerClockProvider,
            customerDomainEventPublisher),
        transactionManager,
        committed);
  }

  @Bean
  GetCustomerHandler getCustomerHandler(
      CustomerRepository customerRepository,
      TenantActivity customerTenantActivity,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new GetCustomerHandler(customerRepository, customerTenantActivity),
        transactionManager);
  }

  @Bean
  ListCustomersHandler listCustomersHandler(
      CustomerReader customerReader,
      TenantActivity customerTenantActivity,
      PlatformTransactionManager transactionManager
  ) {
    // One snapshot, so that the page and the total agree.
    DefaultTransactionAttribute snapshot = new DefaultTransactionAttribute();
    snapshot.setReadOnly(true);
    snapshot.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    return transactional(
        new ListCustomersHandler(customerReader, customerTenantActivity),
        transactionManager,
        snapshot);
  }

  @Bean
  UpdateCustomerHandler updateCustomerHandler(
      CustomerRepository customerRepository,
      TenantActivity customerTenantActivity,
      EventIdGenerator customerEventIdGenerator,
      ClockProvider customerClockProvider,
      DomainEventPublisher customerDomainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new UpdateCustomerHandler(customerRepository, customerTenantActivity,
            customerEventIdGenerator, customerClockProvider,
            customerDomainEventPublisher),
        transactionManager);
  }

  @Bean
  DeactivateCustomerHandler deactivateCustomerHandler(
      CustomerRepository customerRepository,
      TenantActivity customerTenantActivity,
      EventIdGenerator customerEventIdGenerator,
      ClockProvider customerClockProvider,
      DomainEventPublisher customerDomainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new DeactivateCustomerHandler(customerRepository, customerTenantActivity,
            customerEventIdGenerator, customerClockProvider,
            customerDomainEventPublisher),
        transactionManager);
  }

  @Bean
  ReactivateCustomerHandler reactivateCustomerHandler(
      CustomerRepository customerRepository,
      TenantActivity customerTenantActivity,
      EventIdGenerator customerEventIdGenerator,
      ClockProvider customerClockProvider,
      DomainEventPublisher customerDomainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new ReactivateCustomerHandler(customerRepository, customerTenantActivity,
            customerEventIdGenerator, customerClockProvider,
            customerDomainEventPublisher),
        transactionManager);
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
