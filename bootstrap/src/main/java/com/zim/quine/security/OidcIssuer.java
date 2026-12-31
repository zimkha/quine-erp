package com.zim.quine.security;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.util.List;

/**
 * One trusted token issuer. No discovery: keys are fetched from their own
 * address on first use, so starting does not depend on Keycloak being up.
 */
final class OidcIssuer {

  private OidcIssuer() {
  }

  static JwtDecoder decoder(String issuerUri, String jwkSetUri, String audience) {
    if (issuerUri.isBlank() || jwkSetUri.isBlank()) {
      throw new IllegalStateException("The OIDC issuer and JWK set URIs must be set");
    }
    NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
    decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
        JwtValidators.createDefaultWithIssuer(issuerUri),
        new JwtClaimValidator<List<String>>(
            JwtClaimNames.AUD,
            values -> values != null && values.contains(audience))
    ));
    return decoder;
  }
}
