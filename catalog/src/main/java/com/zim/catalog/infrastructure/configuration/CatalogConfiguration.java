package com.zim.catalog.infrastructure.configuration;

import com.zim.catalog.application.handler.CreateProductHandler;
import com.zim.catalog.application.handler.DeactivateProductHandler;
import com.zim.catalog.application.handler.GetProductHandler;
import com.zim.catalog.application.handler.ImportProductsHandler;
import com.zim.catalog.application.handler.ListProductsHandler;
import com.zim.catalog.application.handler.PreviewProductImportHandler;
import com.zim.catalog.application.handler.ReactivateProductHandler;
import com.zim.catalog.application.handler.UpdateProductHandler;
import com.zim.catalog.application.importing.ProductImportValidator;
import com.zim.catalog.application.port.ClockProvider;
import com.zim.catalog.application.port.DomainEventPublisher;
import com.zim.catalog.application.port.EventIdGenerator;
import com.zim.catalog.application.port.ProductFileReader;
import com.zim.catalog.application.port.ProductIdGenerator;
import com.zim.catalog.application.port.ProductReader;
import com.zim.catalog.application.port.TenantActivity;
import com.zim.catalog.domain.repository.ProductRepository;
import com.zim.catalog.domain.valueobject.ProductId;
import com.zim.catalog.infrastructure.event.SpringDomainEventPublisher;
import com.zim.catalog.infrastructure.file.CsvProductFileReader;
import com.zim.catalog.infrastructure.persistence.adapteur.ProductReaderAdapter;
import com.zim.catalog.infrastructure.persistence.adapteur.ProductRepositoryAdapter;
import com.zim.catalog.infrastructure.persistence.mapper.ProductPersistenceMapper;
import com.zim.catalog.infrastructure.persistence.repository.SpringDataProductRepository;
import jakarta.persistence.EntityManager;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.DefaultTransactionAttribute;
import org.springframework.transaction.interceptor.NameMatchTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * The catalog's beans. {@link TenantActivity} has no default here: the
 * application must supply it. Bean names are prefixed where another module
 * declares the same kind of bean.
 */
@Configuration
public class CatalogConfiguration {

  @Bean
  ProductPersistenceMapper productPersistenceMapper() {
    return new ProductPersistenceMapper();
  }

  @Bean
  ProductRepository productRepository(
      SpringDataProductRepository repository, ProductPersistenceMapper mapper,
      EntityManager entityManager
  ) {
    return new ProductRepositoryAdapter(repository, mapper, entityManager);
  }

  @Bean
  ProductReader productReader(
      SpringDataProductRepository repository, ProductPersistenceMapper mapper
  ) {
    return new ProductReaderAdapter(repository, mapper);
  }

  @Bean
  ProductIdGenerator productIdGenerator() {
    return () -> new ProductId(UUID.randomUUID());
  }

  @Bean
  EventIdGenerator catalogEventIdGenerator() {
    return UUID::randomUUID;
  }

  /** Microseconds, as stored: a re-read product has the same date. */
  @Bean
  ClockProvider catalogClockProvider() {
    return () -> Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  @Bean
  DomainEventPublisher catalogDomainEventPublisher(
      ApplicationEventPublisher publisher
  ) {
    return new SpringDomainEventPublisher(publisher);
  }

  @Bean
  CreateProductHandler createProductHandler(
      ProductRepository productRepository,
      TenantActivity tenantActivity,
      ProductIdGenerator productIdGenerator,
      EventIdGenerator catalogEventIdGenerator,
      ClockProvider catalogClockProvider,
      DomainEventPublisher catalogDomainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new CreateProductHandler(productRepository, tenantActivity,
            productIdGenerator, catalogEventIdGenerator, catalogClockProvider,
            catalogDomainEventPublisher),
        transactionManager);
  }

  @Bean
  GetProductHandler getProductHandler(
      ProductRepository productRepository,
      TenantActivity tenantActivity,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new GetProductHandler(productRepository, tenantActivity),
        transactionManager);
  }

  @Bean
  ListProductsHandler listProductsHandler(
      ProductReader productReader,
      TenantActivity tenantActivity,
      PlatformTransactionManager transactionManager
  ) {
    // One snapshot, so that the page and the total agree.
    DefaultTransactionAttribute snapshot = new DefaultTransactionAttribute();
    snapshot.setReadOnly(true);
    snapshot.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    return transactional(
        new ListProductsHandler(productReader, tenantActivity),
        transactionManager,
        snapshot);
  }

  @Bean
  UpdateProductHandler updateProductHandler(
      ProductRepository productRepository,
      TenantActivity tenantActivity,
      EventIdGenerator catalogEventIdGenerator,
      ClockProvider catalogClockProvider,
      DomainEventPublisher catalogDomainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new UpdateProductHandler(productRepository, tenantActivity,
            catalogEventIdGenerator, catalogClockProvider,
            catalogDomainEventPublisher),
        transactionManager);
  }

  @Bean
  DeactivateProductHandler deactivateProductHandler(
      ProductRepository productRepository,
      TenantActivity tenantActivity,
      EventIdGenerator catalogEventIdGenerator,
      ClockProvider catalogClockProvider,
      DomainEventPublisher catalogDomainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new DeactivateProductHandler(productRepository, tenantActivity,
            catalogEventIdGenerator, catalogClockProvider,
            catalogDomainEventPublisher),
        transactionManager);
  }

  @Bean
  ReactivateProductHandler reactivateProductHandler(
      ProductRepository productRepository,
      TenantActivity tenantActivity,
      EventIdGenerator catalogEventIdGenerator,
      ClockProvider catalogClockProvider,
      DomainEventPublisher catalogDomainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new ReactivateProductHandler(productRepository, tenantActivity,
            catalogEventIdGenerator, catalogClockProvider,
            catalogDomainEventPublisher),
        transactionManager);
  }

  @Bean
  ProductFileReader productFileReader() {
    return new CsvProductFileReader();
  }

  @Bean
  ProductImportValidator productImportValidator() {
    return new ProductImportValidator();
  }

  @Bean
  PreviewProductImportHandler previewProductImportHandler(
      ProductFileReader productFileReader,
      ProductImportValidator productImportValidator,
      ProductRepository productRepository,
      TenantActivity tenantActivity,
      PlatformTransactionManager transactionManager
  ) {
    DefaultTransactionAttribute readOnly = new DefaultTransactionAttribute();
    readOnly.setReadOnly(true);
    return transactional(
        new PreviewProductImportHandler(productFileReader,
            productImportValidator, productRepository, tenantActivity),
        transactionManager,
        readOnly);
  }

  @Bean
  ImportProductsHandler importProductsHandler(
      ProductFileReader productFileReader,
      ProductImportValidator productImportValidator,
      ProductRepository productRepository,
      TenantActivity tenantActivity,
      ProductIdGenerator productIdGenerator,
      EventIdGenerator catalogEventIdGenerator,
      ClockProvider catalogClockProvider,
      DomainEventPublisher catalogDomainEventPublisher,
      PlatformTransactionManager transactionManager
  ) {
    return transactional(
        new ImportProductsHandler(productFileReader, productImportValidator,
            productRepository, tenantActivity, productIdGenerator,
            catalogEventIdGenerator, catalogClockProvider,
            catalogDomainEventPublisher),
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
