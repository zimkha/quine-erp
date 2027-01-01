package com.zim.identity.infrastructure.security;

import com.zim.shared.actor.ActorId;
import com.zim.shared.actor.CurrentActorProvider;

public final class IdentityCurrentActorProvider
    implements CurrentActorProvider {

  @Override
  public ActorId currentActor() {
    return new ActorId(SecurityContextPrincipal.require().userId().value());
  }
}
