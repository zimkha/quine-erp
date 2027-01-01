package com.zim.customer;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;


@EnableAutoConfiguration
@EntityScan(
    basePackages =
        "com.zim.customer.infrastructure.persistence.entity"
)
@EnableJpaRepositories(
    basePackages =
        "com.zim.customer.infrastructure.persistence.repository"
)
public class CustomerJpaTestApplication {
}
