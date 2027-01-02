package com.zim.quine;

import com.zim.catalog.infrastructure.configuration.CatalogConfiguration;
import com.zim.catalog.presentation.rest.ProductController;
import com.zim.catalog.presentation.rest.ProductImportController;
import com.zim.catalog.presentation.rest.exception.CatalogApiExceptionHandler;
import com.zim.customer.infrastructure.configuration.CustomerConfiguration;
import com.zim.customer.presentation.rest.CustomerController;
import com.zim.customer.presentation.rest.exception.CustomerApiExceptionHandler;
import com.zim.identity.infrastructure.configuration.IdentityConfiguration;
import com.zim.identity.presentation.rest.MeController;
import com.zim.identity.presentation.rest.UserController;
import com.zim.identity.presentation.rest.exception.IdentityApiExceptionHandler;
import com.zim.organization.infrastructure.configuration.OrganizationConfiguration;
import com.zim.organization.presentation.rest.OrganizationController;
import com.zim.organization.presentation.rest.OwnOrganizationController;
import com.zim.organization.presentation.rest.PlatformOrganizationController;
import com.zim.organization.presentation.rest.TenantOrganizationController;
import com.zim.organization.presentation.rest.exception.ApiExceptionHandler;
import com.zim.shared.web.WebSharedConfiguration;
import com.zim.supplier.infrastructure.configuration.SupplierConfiguration;
import com.zim.supplier.presentation.rest.SupplierController;
import com.zim.supplier.presentation.rest.exception.SupplierApiExceptionHandler;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

// No in-memory user with a generated password: Keycloak is the only way in.
@EnableAutoConfiguration(exclude = UserDetailsServiceAutoConfiguration.class)
@ComponentScan("com.zim.quine")
@EntityScan(basePackages = {
    "com.zim.organization.infrastructure.persistence.entity",
    "com.zim.identity.infrastructure.persistence.entity",
    "com.zim.catalog.infrastructure.persistence.entity",
    "com.zim.customer.infrastructure.persistence.entity",
    "com.zim.supplier.infrastructure.persistence.entity"
})
@EnableJpaRepositories(basePackages = {
    "com.zim.organization.infrastructure.persistence.repository",
    "com.zim.identity.infrastructure.persistence.repository",
    "com.zim.catalog.infrastructure.persistence.repository",
    "com.zim.customer.infrastructure.persistence.repository",
    "com.zim.supplier.infrastructure.persistence.repository"
})
@Import({
    OrganizationConfiguration.class,
    IdentityConfiguration.class,
    OrganizationController.class,
    OwnOrganizationController.class,
    TenantOrganizationController.class,
    PlatformOrganizationController.class,
    MeController.class,
    UserController.class,
    IdentityApiExceptionHandler.class,
    ApiExceptionHandler.class,
    CatalogConfiguration.class,
    ProductController.class,
    ProductImportController.class,
    CatalogApiExceptionHandler.class,
    CustomerConfiguration.class,
    CustomerController.class,
    CustomerApiExceptionHandler.class,
    SupplierConfiguration.class,
    SupplierController.class,
    SupplierApiExceptionHandler.class,
    WebSharedConfiguration.class
})
public class QuineApplication {

  public static void main(String[] args) {
    SpringApplication.run(QuineApplication.class, args);
  }
}
