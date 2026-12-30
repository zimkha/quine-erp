package com.zim.identity.infrastructure.security;

import com.zim.identity.application.handler.ResolveSubjectHandler;
import com.zim.identity.application.result.ResolvedSubject;
import com.zim.identity.domain.valueobject.IdentitySubject;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.authentication.BadCredentialsException;

import java.util.Objects;

/**
 * Turns a validated token into our user. Only {@code sub} is read: tenant,
 * stores and role come from the database, on every request.
 */
public final class SubjectAuthenticationConverter
    implements Converter<Jwt, AbstractAuthenticationToken> {

  private final ResolveSubjectHandler resolveSubject;

  public SubjectAuthenticationConverter(ResolveSubjectHandler resolveSubject) {
    this.resolveSubject = Objects.requireNonNull(resolveSubject);
  }

  @Override
  public AbstractAuthenticationToken convert(Jwt token) {
    String subject = token.getSubject();
    ResolvedSubject user = subject == null || subject.isBlank()
        || subject.length() > 255
        ? null
        : resolveSubject.handle(new IdentitySubject(subject)).orElse(null);
    if (user == null) {
      throw new BadCredentialsException("Unknown subject");
    }
    return new PrincipalAuthentication(
        new AuthenticatedUser(
            user.userId(), user.tenantId(), user.role(), user.storeIds()),
        subject,
        user.role().name()
    );
  }
}
