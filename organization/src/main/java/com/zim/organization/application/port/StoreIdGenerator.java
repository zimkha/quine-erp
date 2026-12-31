package com.zim.organization.application.port;

import com.zim.shared.domain.StoreId;

@FunctionalInterface
public interface StoreIdGenerator {

    StoreId generate();
}
