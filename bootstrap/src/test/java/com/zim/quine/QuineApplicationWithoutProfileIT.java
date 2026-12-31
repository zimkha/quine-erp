package com.zim.quine;

import com.zim.identity.infrastructure.security.IdentityCurrentStoreProvider;
import com.zim.identity.infrastructure.security.IdentityCurrentTenantProvider;
import com.zim.shared.store.CurrentStoreProvider;
import com.zim.shared.tenant.CurrentTenantProvider;
import com.zim.testsupport.FakeIdentityProvider;
import org.springframework.context.annotation.Import;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/** With no profile the app must start, and the only provider fails closed. */
@SpringBootTest(
    classes = QuineApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(FakeIdentityProvider.Configuration.class)
class QuineApplicationWithoutProfileIT {

  @DynamicPropertySource
  static void configurePostgres(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", PostgresContainerSupport.POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", PostgresContainerSupport.POSTGRES::getUsername);
    registry.add("spring.datasource.password", PostgresContainerSupport.POSTGRES::getPassword);
  }

  @Autowired
  CurrentTenantProvider tenantProvider;

  @Autowired
  CurrentStoreProvider storeProvider;

  @Test
  void shouldStartWithTheProvidersBackedByTheDatabase() {
    assertThat(storeProvider).isInstanceOf(IdentityCurrentStoreProvider.class);
    assertThat(tenantProvider).isInstanceOf(IdentityCurrentTenantProvider.class);
  }

  /** The configured key address is unreachable here: refused, but not as a bad token. */
  @Test
  void shouldAnswer503WhenTheSigningKeysCannotBeFetched() throws Exception {
    var encoder = java.util.Base64.getUrlEncoder().withoutPadding();
    String token = encoder.encodeToString("{\"alg\":\"RS256\",\"kid\":\"k\"}".getBytes())
        + "." + encoder.encodeToString("{\"sub\":\"s\"}".getBytes()) + ".c2ln";

    var response = java.net.http.HttpClient.newHttpClient().send(
        java.net.http.HttpRequest.newBuilder(
                java.net.URI.create("http://localhost:" + port + "/api/me"))
            .header("Authorization", "Bearer " + token)
            .build(),
        java.net.http.HttpResponse.BodyHandlers.ofString());

    assertThat(response.statusCode()).isEqualTo(503);
    assertThat(response.body()).contains("IDENTITY_PROVIDER_UNAVAILABLE");
  }

  @org.springframework.boot.test.web.server.LocalServerPort
  int port;
}
