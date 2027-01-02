package com.zim.supplier;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;


@EnableAutoConfiguration
@EntityScan(
    basePackages =
        "com.zim.supplier.infrastructure.persistence.entity"
)
@EnableJpaRepositories(
    basePackages =
        "com.zim.supplier.infrastructure.persistence.repository"
)
public class SupplierJpaTestApplication {
}
