package com.zim.identity.infrastructure.security;

import com.zim.identity.domain.model.PlatformAdmin;
import com.zim.identity.domain.repository.PlatformAdminRepository;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.PlatformAdminId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PlatformSubjectAuthenticationConverterTest {

  private final PlatformAdminRepository admins =
      mock(PlatformAdminRepository.class);
  private final PlatformSubjectAuthenticationConverter converter =
      new PlatformSubjectAuthenticationConverter(admins);

  @Test
  void shouldGrantTheRoleToAnActiveAdmin() {
    known("sub-1", true);

    assertThat(converter.convert(jwt("sub-1")).getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactly("ROLE_PLATFORM_ADMIN");
  }

  @Test
  void shouldRefuseAnInactiveAdmin() {
    known("sub-1", false);

    assertThatThrownBy(() -> converter.convert(jwt("sub-1")))
        .isInstanceOf(BadCredentialsException.class);
  }

  /** Any account of the platform realm is not an administrator. */
  @ParameterizedTest
  @ValueSource(strings = {"nobody", " "})
  void shouldRefuseASubjectWithoutAnAdminRow(String subject) {
    assertThatThrownBy(() -> converter.convert(jwt(subject)))
        .isInstanceOf(BadCredentialsException.class);
  }

  @Test
  void shouldRefuseAnOversizedSubject() {
    assertThatThrownBy(() -> converter.convert(jwt("a".repeat(256))))
        .isInstanceOf(BadCredentialsException.class);
  }

  private void known(String subject, boolean active) {
    when(admins.findBySubject(new IdentitySubject(subject))).thenReturn(
        Optional.of(new PlatformAdmin(
            new PlatformAdminId(UUID.randomUUID()),
            new IdentitySubject(subject),
            new Email("admin@example.com"),
            active,
            Instant.now())));
  }

  private static Jwt jwt(String subject) {
    return Jwt.withTokenValue("token").header("alg", "RS256")
        .subject(subject).build();
  }
}
