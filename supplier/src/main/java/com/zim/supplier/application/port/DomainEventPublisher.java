package com.zim.supplier.application.port;

import com.zim.shared.domain.DomainEvent;

import java.util.Collection;

/** Publishes an aggregate's events, inside the command's transaction. */
@FunctionalInterface
public interface DomainEventPublisher {

  void publish(Collection<DomainEvent> domainEvents);
}
