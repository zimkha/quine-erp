package com.zim.identity.infrastructure.security;

import com.zim.identity.domain.model.PlatformAdmin;
import com.zim.identity.domain.repository.PlatformAdminRepository;
import com.zim.identity.domain.valueobject.IdentitySubject;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.authentication.BadCredentialsException;

import java.util.Objects;

/** A platform token is only worth the active admin row behind its subject. */
public final class PlatformSubjectAuthenticationConverter
    implements Converter<Jwt, AbstractAuthenticationToken> {

  public static final String ROLE = "PLATFORM_ADMIN";

  private final PlatformAdminRepository repository;

  public PlatformSubjectAuthenticationConverter(
      PlatformAdminRepository repository
  ) {
    this.repository = Objects.requireNonNull(repository);
  }

  @Override
  public AbstractAuthenticationToken convert(Jwt token) {
    String subject = token.getSubject();
    PlatformAdmin admin = subject == null || subject.isBlank()
        || subject.length() > 255
        ? null
        : repository.findBySubject(new IdentitySubject(subject))
            .filter(PlatformAdmin::active)
            .orElse(null);
    if (admin == null) {
      throw new BadCredentialsException("Unknown platform subject");
    }
    return new PrincipalAuthentication(admin.id(), subject, ROLE);
  }
}
