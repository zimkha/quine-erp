package com.zim.supplier.infrastructure.persistence.adapteur;

import com.zim.supplier.domain.model.Supplier;
import com.zim.supplier.domain.repository.SupplierRepository;
import com.zim.supplier.domain.rule.SupplierCodeMustBeUniqueRule;
import com.zim.supplier.domain.rule.SupplierPhoneMustBeUniqueRule;
import com.zim.supplier.domain.valueobject.SupplierCode;
import com.zim.supplier.domain.valueobject.SupplierId;
import com.zim.shared.value.PhoneNumber;
import com.zim.supplier.infrastructure.persistence.mapper.SupplierPersistenceMapper;
import com.zim.supplier.infrastructure.persistence.repository.SpringDataSupplierRepository;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Objects;
import java.util.Optional;

public class SupplierRepositoryAdapter implements SupplierRepository {

  private final SpringDataSupplierRepository repository;
  private final SupplierPersistenceMapper mapper;

  public SupplierRepositoryAdapter(
      SpringDataSupplierRepository repository, SupplierPersistenceMapper mapper
  ) {
    this.repository = Objects.requireNonNull(repository);
    this.mapper = Objects.requireNonNull(mapper);
  }

  @Override
  public void add(Supplier supplier) {
    try {
      repository.saveAndFlush(mapper.toEntity(supplier));
    } catch (DataIntegrityViolationException exception) {
      // Two creations at once: the constraint is what decides.
      if (violates(exception, "uk_suppliers_tenant_code")) {
        throw new BusinessRuleViolationException(
            new SupplierCodeMustBeUniqueRule(true));
      }
      if (violates(exception, "uk_suppliers_tenant_phone")) {
        throw new BusinessRuleViolationException(
            new SupplierPhoneMustBeUniqueRule(true));
      }
      throw exception;
    }
  }

  @Override
  public Optional<Supplier> findById(TenantId tenantId, SupplierId supplierId) {
    return repository
        .findByIdAndTenantId(supplierId.value(), tenantId.value())
        .map(mapper::toDomain);
  }

  @Override
  public boolean existsByCode(TenantId tenantId, SupplierCode code) {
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
