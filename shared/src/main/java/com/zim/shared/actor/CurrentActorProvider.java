package com.zim.shared.actor;

/** The authenticated user of the request. Fails closed. */
@FunctionalInterface
public interface CurrentActorProvider {

  ActorId currentActor();
}
