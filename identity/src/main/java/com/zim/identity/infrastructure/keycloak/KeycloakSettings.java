package com.zim.identity.infrastructure.keycloak;

import java.net.URI;

/** How to reach the Keycloak admin API. The secret is never printed. */
public record KeycloakSettings(
    String url,
    String realm,
    String clientId,
    String clientSecret
) {

  public KeycloakSettings {
    require(url, "quine.security.keycloak.url (QUINE_KEYCLOAK_URL)");
    require(realm, "quine.security.keycloak.realm");
    require(clientId, "quine.security.keycloak.client-id");
    require(clientSecret, "quine.security.keycloak.client-secret "
        + "(QUINE_KEYCLOAK_PROVISIONER_SECRET)");
    URI.create(url);
  }

  private static void require(String value, String name) {
    if (value == null || value.isBlank()) {
      throw new IllegalStateException(name + " must be set");
    }
  }

  @Override
  public String toString() {
    return "KeycloakSettings[url=" + url + ", realm=" + realm
        + ", clientId=" + clientId + ", clientSecret=[PROTECTED]]";
  }
}
