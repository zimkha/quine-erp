package com.zim.supplier.infrastructure.event;

import com.zim.supplier.application.port.DomainEventPublisher;
import com.zim.shared.domain.DomainEvent;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Collection;
import java.util.Objects;

/** Synchronous Spring events, inside the command's transaction; no outbox. */
public final class SpringDomainEventPublisher implements DomainEventPublisher {

  private final ApplicationEventPublisher publisher;

  public SpringDomainEventPublisher(ApplicationEventPublisher publisher) {
    this.publisher = Objects.requireNonNull(publisher);
  }

  @Override
  public void publish(Collection<DomainEvent> events) {
    events.forEach(publisher::publishEvent);
  }
}
