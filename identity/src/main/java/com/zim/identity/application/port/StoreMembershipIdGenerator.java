package com.zim.identity.application.port;

import com.zim.identity.domain.valueobject.StoreMembershipId;

@FunctionalInterface
public interface StoreMembershipIdGenerator {

  StoreMembershipId generate();
}
