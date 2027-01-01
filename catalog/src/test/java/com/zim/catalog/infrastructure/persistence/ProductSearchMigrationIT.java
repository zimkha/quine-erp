package com.zim.catalog.infrastructure.persistence;

import com.zim.catalog.infrastructure.persistence.support.PostgresIntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.DriverManager;

import static org.assertj.core.api.Assertions.assertThat;

/** V2 fills the search column of the products that already exist. */
class ProductSearchMigrationIT {

  @Test
  void shouldFillTheSearchColumnOfExistingProducts() throws Exception {
    var container = PostgresIntegrationTest.container();
    try (var admin = DriverManager.getConnection(container.getJdbcUrl(),
             container.getUsername(), container.getPassword())) {
      admin.createStatement().execute("CREATE DATABASE search_migration");
    }
    String url = container.getJdbcUrl()
        .replace("/" + container.getDatabaseName(), "/search_migration");
    flyway(url).target("1").load().migrate();

    try (var connection = DriverManager.getConnection(
             url, container.getUsername(), container.getPassword());
         var statement = connection.createStatement()) {
      statement.execute(
          "INSERT INTO catalog.products (id, tenant_id, sku, name, unit, "
              + "status, created_at, version) VALUES (gen_random_uuid(), "
              + "gen_random_uuid(), 'A', 'Béton Œuvre', 'BAG', 'ACTIVE', now(), 0)");
      flyway(url).load().migrate();

      var result = statement.executeQuery(
          "SELECT name_search FROM catalog.products");
      assertThat(result.next()).isTrue();
      assertThat(result.getString(1)).isEqualTo("beton oeuvre");
    }
  }

  private static org.flywaydb.core.api.configuration.FluentConfiguration flyway(
      String url
  ) {
    var container = PostgresIntegrationTest.container();
    return Flyway.configure()
        .dataSource(url, container.getUsername(), container.getPassword())
        .locations("classpath:db/migration/catalog")
        .schemas("catalog")
        .defaultSchema("catalog");
  }
}
