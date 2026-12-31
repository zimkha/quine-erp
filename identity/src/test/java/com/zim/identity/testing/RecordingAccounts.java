package com.zim.identity.testing;

import com.zim.identity.application.port.IdentityProviderAccounts;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.PlainPassword;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RecordingAccounts implements IdentityProviderAccounts {

  public final List<IdentitySubject> created = new ArrayList<>();

  @Override
  public IdentitySubject create(Email email, PlainPassword password) {
    IdentitySubject subject =
        new IdentitySubject(UUID.randomUUID().toString());
    created.add(subject);
    return subject;
  }

  @Override
  public void delete(IdentitySubject subject) {
    created.remove(subject);
  }
}
