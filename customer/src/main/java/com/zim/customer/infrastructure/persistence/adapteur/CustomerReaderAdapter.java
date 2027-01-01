package com.zim.customer.infrastructure.persistence.adapteur;

import com.zim.customer.application.port.CustomerReader;
import com.zim.customer.application.query.ListCustomersQuery;
import com.zim.customer.application.result.CustomerPage;
import com.zim.customer.application.result.CustomerResult;
import com.zim.customer.domain.model.CustomerStatus;
import com.zim.customer.domain.model.CustomerType;
import com.zim.customer.domain.valueobject.PhoneNumber;
import com.zim.customer.infrastructure.persistence.entity.CustomerEntity;
import com.zim.customer.infrastructure.persistence.mapper.CustomerPersistenceMapper;
import com.zim.customer.infrastructure.persistence.repository.SpringDataCustomerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public class CustomerReaderAdapter implements CustomerReader {

  private final SpringDataCustomerRepository repository;
  private final CustomerPersistenceMapper mapper;

  public CustomerReaderAdapter(
      SpringDataCustomerRepository repository, CustomerPersistenceMapper mapper
  ) {
    this.repository = Objects.requireNonNull(repository);
    this.mapper = Objects.requireNonNull(mapper);
  }

  @Override
  public CustomerPage find(ListCustomersQuery query) {
    String text = query.text() == null ? "" : query.text();
    Page<CustomerEntity> found = repository.search(
        query.tenantId().value(),
        names(query.status(), CustomerStatus.values()),
        names(query.type(), CustomerType.values()),
        query.city() == null ? "" : query.city(),
        text,
        PhoneNumber.searchDigits(text).orElse(""),
        PageRequest.of(query.page(), query.size()));
    return new CustomerPage(
        found.getContent().stream()
            .map(entity -> CustomerResult.from(mapper.toDomain(entity)))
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
