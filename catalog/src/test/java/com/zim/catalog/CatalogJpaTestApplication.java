package com.zim.catalog;


import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;


@EnableAutoConfiguration
@EntityScan(
    basePackages =
        "com.zim.catalog.infrastructure.persistence.entity"
)
@EnableJpaRepositories(
    basePackages =
        "com.zim.catalog.infrastructure.persistence.repository"
)
public class CatalogJpaTestApplication {
}
