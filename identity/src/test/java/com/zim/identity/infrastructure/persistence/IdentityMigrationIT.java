package com.zim.identity.infrastructure.persistence;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** V2 applies to a database that already holds users; V3 refuses to. */
class IdentityMigrationIT {

  @Test
  void shouldAddStoreMembershipsWithoutTouchingExistingUsers() throws Exception {
    try (PostgreSQLContainer postgres =
        new PostgreSQLContainer("postgres:17-alpine")
            .withPassword(UUID.randomUUID().toString())) {
      postgres.start();
      migrate(postgres, "1");
      try (Connection connection = DriverManager.getConnection(
          postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
          Statement statement = connection.createStatement()) {
        statement.executeUpdate(
            "INSERT INTO identity.users "
                + "(id, tenant_id, email, password_hash, owner, created_at) "
                + "VALUES (gen_random_uuid(), gen_random_uuid(), "
                + "'a@example.com', 'x', true, now())");

        migrate(postgres, "2");

        try (ResultSet result = statement.executeQuery(
            "SELECT (SELECT count(*) FROM identity.users), "
                + "(SELECT count(*) FROM identity.store_memberships)")) {
          result.next();
          assertThat(result.getInt(1)).isEqualTo(1);
          assertThat(result.getInt(2)).isZero();
        }

        // Those users have no account at the identity provider (T7c').
        assertThatThrownBy(() -> migrate(postgres, "latest"))
            .hasMessageContaining("identity_subject");

        statement.executeUpdate("DELETE FROM identity.users");
        migrate(postgres, "latest");
      }
    }
  }

  private static void migrate(PostgreSQLContainer postgres, String target) {
    Flyway.configure()
        .dataSource(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
        .schemas("identity")
        .locations("classpath:db/migration/identity")
        .target(target)
        .load()
        .migrate();
  }
}
