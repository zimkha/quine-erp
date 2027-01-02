package com.zim.quine.security;

import com.zim.identity.application.handler.ResolveSubjectHandler;
import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.domain.repository.PlatformAdminRepository;
import com.zim.identity.infrastructure.security.IdentityCurrentActorProvider;
import com.zim.identity.infrastructure.security.IdentityCurrentPlatformAdminProvider;
import com.zim.identity.infrastructure.security.IdentityCurrentStoreProvider;
import com.zim.identity.infrastructure.security.IdentityCurrentTenantProvider;
import com.zim.identity.infrastructure.security.PlatformSubjectAuthenticationConverter;
import com.zim.identity.infrastructure.security.SubjectAuthenticationConverter;
import com.zim.shared.actor.CurrentActorProvider;
import com.zim.shared.store.CurrentStoreProvider;
import com.zim.shared.tenant.CurrentPlatformAdminProvider;
import com.zim.shared.tenant.CurrentTenantProvider;
import com.zim.shared.tenant.TenantNotResolvedException;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * Who may call what. Keycloak says who the caller is; the role that decides
 * comes from our database. A new route is refused to everyone but the owner
 * until it is listed here.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {

  private static final String OWNER = "OWNER";
  private static final String MANAGER = "MANAGER";

  /** Platform operators: another Keycloak realm, another kind of account. */
  @Bean
  @Order(1)
  SecurityFilterChain platformChain(
      HttpSecurity http,
      PlatformAdminRepository admins,
      JsonMapper jsonMapper,
      @Value("${quine.security.platform-oidc.issuer-uri}") String issuerUri,
      @Value("${quine.security.platform-oidc.jwk-set-uri}") String jwkSetUri
  ) throws Exception {
    SecurityErrorWriter errors = new SecurityErrorWriter(jsonMapper);
    var entryPoint = errors.unauthenticated(
        "AUTHENTICATION_REQUIRED", "Authentication is required");
    var decoder = OidcIssuer.decoder(issuerUri, jwkSetUri, "quine-platform-api");
    var converter = new PlatformSubjectAuthenticationConverter(admins);

    stateless(http.securityMatcher("/api/platform/**"))
        .authorizeHttpRequests(requests -> requests
            .anyRequest().hasRole(PlatformSubjectAuthenticationConverter.ROLE))
        .oauth2ResourceServer(server -> server
            .withObjectPostProcessor(failuresOf(errors.failure(entryPoint)))
            .authenticationEntryPoint(entryPoint)
            .accessDeniedHandler(errors.accessDenied())
            .jwt(jwt -> jwt
                .decoder(decoder)
                .jwtAuthenticationConverter(converter)))
        .exceptionHandling(handling -> handling
            .authenticationEntryPoint(entryPoint)
            .accessDeniedHandler(errors.accessDenied()));
    return http.build();
  }

  /** Everything else: tenant users. */
  @Bean
  @Order(2)
  SecurityFilterChain tenantChain(
      HttpSecurity http,
      ResolveSubjectHandler resolveSubject,
      JsonMapper jsonMapper,
      @Value("${quine.security.oidc.issuer-uri}") String issuerUri,
      @Value("${quine.security.oidc.jwk-set-uri}") String jwkSetUri
  ) throws Exception {
    SecurityErrorWriter errors = new SecurityErrorWriter(jsonMapper);
    var entryPoint = errors.unauthenticated(
        TenantNotResolvedException.CODE, TenantNotResolvedException.MESSAGE);
    var decoder = OidcIssuer.decoder(issuerUri, jwkSetUri, "quine-api");
    var converter = new SubjectAuthenticationConverter(resolveSubject);

    stateless(http)
        .authorizeHttpRequests(requests -> requests
            .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
            .requestMatchers(HttpMethod.POST, "/api/organizations").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/me", "/api/me/stores")
            .authenticated()
            .requestMatchers(HttpMethod.GET, "/api/organization")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.POST,
                "/api/organizations/*/stores",
                "/api/organizations/*/stores/*/deactivation")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.PUT, "/api/organizations/*/headquarters")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.GET, "/api/products", "/api/products/*")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.POST, "/api/products")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.POST,
                "/api/products/imports", "/api/products/imports/preview")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.PUT, "/api/products/*")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.POST,
                "/api/products/*/deactivation",
                "/api/products/*/reactivation")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.GET,
                "/api/customers", "/api/customers/*")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.POST, "/api/customers")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.PUT, "/api/customers/*")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.POST,
                "/api/customers/*/deactivation",
                "/api/customers/*/reactivation")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.GET,
                "/api/suppliers", "/api/suppliers/*")
            .hasAnyRole(OWNER, MANAGER)
            .requestMatchers(HttpMethod.POST, "/api/suppliers")
            .hasAnyRole(OWNER, MANAGER)
            // Closure, users, and anything not listed above.
            .anyRequest().hasRole(OWNER))
        .oauth2ResourceServer(server -> server
            .withObjectPostProcessor(failuresOf(errors.failure(entryPoint)))
            .authenticationEntryPoint(entryPoint)
            .accessDeniedHandler(errors.accessDenied())
            .jwt(jwt -> jwt
                .decoder(decoder)
                .jwtAuthenticationConverter(converter)))
        .exceptionHandling(handling -> handling
            .authenticationEntryPoint(entryPoint)
            .accessDeniedHandler(errors.accessDenied()));
    return http.build();
  }

  @Bean
  CurrentTenantProvider currentTenantProvider() {
    return new IdentityCurrentTenantProvider();
  }

  @Bean
  CurrentActorProvider currentActorProvider() {
    return new IdentityCurrentActorProvider();
  }

  @Bean
  CurrentPlatformAdminProvider currentPlatformAdminProvider() {
    return new IdentityCurrentPlatformAdminProvider();
  }

  @Bean
  CurrentStoreProvider currentStoreProvider(StoreDirectory storeDirectory) {
    return new IdentityCurrentStoreProvider(storeDirectory);
  }

  private static ObjectPostProcessor<BearerTokenAuthenticationFilter> failuresOf(
      AuthenticationFailureHandler handler
  ) {
    return new ObjectPostProcessor<>() {
      @Override
      public <O extends BearerTokenAuthenticationFilter> O postProcess(O filter) {
        filter.setAuthenticationFailureHandler(handler);
        return filter;
      }
    };
  }

  /** Bearer tokens only: no cookie, so no session and no CSRF. */
  private static HttpSecurity stateless(HttpSecurity http) throws Exception {
    return http
        .csrf(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .sessionManagement(sessions ->
            sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
  }
}
