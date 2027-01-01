package com.zim.customer.infrastructure.persistence.adapteur;

import com.zim.customer.domain.model.Customer;
import com.zim.customer.domain.repository.CustomerRepository;
import com.zim.customer.domain.rule.CustomerCodeMustBeUniqueRule;
import com.zim.customer.domain.rule.CustomerPhoneMustBeUniqueRule;
import com.zim.customer.domain.valueobject.CustomerCode;
import com.zim.customer.domain.valueobject.CustomerId;
import com.zim.customer.domain.valueobject.PhoneNumber;
import com.zim.customer.infrastructure.persistence.mapper.CustomerPersistenceMapper;
import com.zim.customer.infrastructure.persistence.repository.SpringDataCustomerRepository;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Objects;
import java.util.Optional;

public class CustomerRepositoryAdapter implements CustomerRepository {

  private final SpringDataCustomerRepository repository;
  private final CustomerPersistenceMapper mapper;

  public CustomerRepositoryAdapter(
      SpringDataCustomerRepository repository, CustomerPersistenceMapper mapper
  ) {
    this.repository = Objects.requireNonNull(repository);
    this.mapper = Objects.requireNonNull(mapper);
  }

  @Override
  public void add(Customer customer) {
    try {
      repository.saveAndFlush(mapper.toEntity(customer));
    } catch (DataIntegrityViolationException exception) {
      // Two creations at once: the constraint is what decides.
      if (violates(exception, "uk_customers_tenant_code")) {
        throw new BusinessRuleViolationException(
            new CustomerCodeMustBeUniqueRule(true));
      }
      if (violates(exception, "uk_customers_tenant_phone")) {
        throw new BusinessRuleViolationException(
            new CustomerPhoneMustBeUniqueRule(true));
      }
      throw exception;
    }
  }

  @Override
  public Optional<Customer> findById(TenantId tenantId, CustomerId customerId) {
    return repository
        .findByIdAndTenantId(customerId.value(), tenantId.value())
        .map(mapper::toDomain);
  }

  @Override
  public boolean existsByCode(TenantId tenantId, CustomerCode code) {
    return repository.existsByTenantIdAndCode(tenantId.value(), code.value());
  }

  @Override
  public boolean existsByPhone(TenantId tenantId, PhoneNumber phone) {
    return repository.existsByTenantIdAndPhone(tenantId.value(), phone.value());
  }

  private static boolean violates(
      DataIntegrityViolationException exception, String constraintName
  ) {
    for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation) {
        return constraintName.equalsIgnoreCase(violation.getConstraintName());
      }
    }
    return false;
  }
}
