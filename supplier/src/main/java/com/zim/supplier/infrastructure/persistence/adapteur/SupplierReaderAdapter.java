package com.zim.supplier.infrastructure.persistence.adapteur;

import com.zim.supplier.application.port.SupplierReader;
import com.zim.supplier.application.query.ListSuppliersQuery;
import com.zim.supplier.application.result.SupplierPage;
import com.zim.supplier.application.result.SupplierResult;
import com.zim.supplier.domain.model.SupplierStatus;
import com.zim.shared.value.PhoneNumber;
import com.zim.supplier.infrastructure.persistence.entity.SupplierEntity;
import com.zim.supplier.infrastructure.persistence.mapper.SupplierPersistenceMapper;
import com.zim.supplier.infrastructure.persistence.repository.SpringDataSupplierRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public class SupplierReaderAdapter implements SupplierReader {

  private final SpringDataSupplierRepository repository;
  private final SupplierPersistenceMapper mapper;

  public SupplierReaderAdapter(
      SpringDataSupplierRepository repository, SupplierPersistenceMapper mapper
  ) {
    this.repository = Objects.requireNonNull(repository);
    this.mapper = Objects.requireNonNull(mapper);
  }

  @Override
  public SupplierPage find(ListSuppliersQuery query) {
    String text = query.text() == null ? "" : query.text();
    Page<SupplierEntity> found = repository.search(
        query.tenantId().value(),
        names(query.status(), SupplierStatus.values()),
        query.city() == null ? "" : query.city(),
        text,
        PhoneNumber.searchDigits(text).orElse(""),
        PageRequest.of(query.page(), query.size()));
    return new SupplierPage(
        found.getContent().stream()
            .map(entity -> SupplierResult.from(mapper.toDomain(entity)))
            .toList(),
        query.page(),
        query.size(),
        found.getTotalElements());
  }

  private static <E extends Enum<E>> List<String> names(E asked, E[] all) {
    return asked == null
        ? Arrays.stream(all).map(Enum::name).toList()
        : List.of(asked.name());
  }
}
