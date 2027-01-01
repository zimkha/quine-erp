package com.zim.identity.infrastructure.security;

import com.zim.identity.application.handler.ResolveSubjectHandler;
import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.application.port.StoreSnapshot;
import com.zim.identity.application.result.ResolvedSubject;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.shared.store.StoreNotFoundException;
import com.zim.shared.store.StoreNotSelectedException;
import com.zim.shared.tenant.TenantNotResolvedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityAdaptersTest {

  private final TenantId tenant = TenantId.generate();
  private final StoreId store = StoreId.generate();
  private final StoreDirectory directory = mock(StoreDirectory.class);
  private final ResolveSubjectHandler resolve = mock(ResolveSubjectHandler.class);
  private final SubjectAuthenticationConverter converter =
      new SubjectAuthenticationConverter(resolve);

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
    RequestContextHolder.resetRequestAttributes();
  }

  /** Whatever the token claims, only the database decides. */
  @Test
  void shouldTakeTenantAndRoleFromTheDatabaseAndIgnoreClaims() {
    knownAs(Role.STAFF);
    Jwt token = jwt("sub-1", "tenantId", TenantId.generate().toString());

    var authentication = converter.convert(token);

    assertThat(authentication.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactly("ROLE_STAFF");
    SecurityContextHolder.getContext().setAuthentication(authentication);
    assertThat(new IdentityCurrentTenantProvider().currentTenant())
        .isEqualTo(tenant);
  }

  @Test
  void shouldRefuseAnUnknownSubject() {
    when(resolve.handle(new IdentitySubject("nobody")))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> converter.convert(jwt("nobody", "x", "y")))
        .isInstanceOf(BadCredentialsException.class);
  }

  @Test
  void shouldHaveNoTenantAndNoStoreWithoutAuthentication() {
    assertThatThrownBy(() -> new IdentityCurrentTenantProvider().currentTenant())
        .isInstanceOf(TenantNotResolvedException.class);
    assertThatThrownBy(
        () -> new IdentityCurrentStoreProvider(directory).currentStore())
        .isInstanceOf(TenantNotResolvedException.class);
  }

  @Test
  void shouldGrantOnlyAnActiveStoreTheUserIsAttachedTo() {
    authenticate();
    var provider = new IdentityCurrentStoreProvider(directory);

    requestStore(null);
    assertThatThrownBy(provider::currentStore)
        .isInstanceOf(StoreNotSelectedException.class);

    requestStore(StoreId.generate().toString());
    assertThatThrownBy(provider::currentStore)
        .isInstanceOf(StoreNotFoundException.class);

    requestStore(store.toString());
    when(directory.find(tenant, store)).thenReturn(snapshot(false));
    assertThatThrownBy(provider::currentStore)
        .isInstanceOf(StoreNotFoundException.class);

    when(directory.find(tenant, store)).thenReturn(snapshot(true));
    assertThat(provider.currentStore()).isEqualTo(store);
  }

  private void authenticate() {
    knownAs(Role.STAFF);
    SecurityContextHolder.getContext()
        .setAuthentication(converter.convert(jwt("sub-1", "x", "y")));
  }

  @Test
  void shouldGiveTheAuthenticatedUserAsActorAndFailClosed() {
    assertThatThrownBy(() -> new IdentityCurrentActorProvider().currentActor())
        .isInstanceOf(TenantNotResolvedException.class);

    UserId user = UserId.generate();
    when(resolve.handle(new IdentitySubject("sub-1"))).thenReturn(Optional.of(
        new ResolvedSubject(user, tenant, Role.MANAGER, Set.of())));
    SecurityContextHolder.getContext()
        .setAuthentication(converter.convert(jwt("sub-1", "x", "y")));

    assertThat(new IdentityCurrentActorProvider().currentActor().value())
        .isEqualTo(user.value());
  }

  private void knownAs(Role role) {
    when(resolve.handle(new IdentitySubject("sub-1"))).thenReturn(Optional.of(
        new ResolvedSubject(UserId.generate(), tenant, role, Set.of(store))));
  }

  private Optional<StoreSnapshot> snapshot(boolean active) {
    return Optional.of(new StoreSnapshot(store, "CODE", "Name", active));
  }

  private static Jwt jwt(String subject, String claim, String value) {
    return Jwt.withTokenValue("token")
        .header("alg", "RS256")
        .subject(subject)
        .claim(claim, value)
        .claim("realm_access", java.util.Map.of("roles", List.of("OWNER")))
        .build();
  }

  private static void requestStore(String value) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    if (value != null) {
      request.addHeader("X-Store-Id", value);
    }
    RequestContextHolder.setRequestAttributes(
        new ServletRequestAttributes(request));
  }
}
