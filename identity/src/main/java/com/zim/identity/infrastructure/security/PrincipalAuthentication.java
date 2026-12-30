package com.zim.identity.infrastructure.security;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

/** An authenticated caller with the one role the database gives them. */
final class PrincipalAuthentication extends AbstractAuthenticationToken {

  private final transient Object principal;
  private final String name;

  PrincipalAuthentication(Object principal, String name, String role) {
    super(List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    this.principal = principal;
    this.name = name;
    setAuthenticated(true);
  }

  @Override
  public Object getPrincipal() {
    return principal;
  }

  @Override
  public Object getCredentials() {
    return "";
  }

  @Override
  public String getName() {
    return name;
  }
}
