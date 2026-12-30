package com.zim.identity.domain.repository;

import com.zim.identity.domain.model.PlatformAdmin;
import com.zim.identity.domain.valueobject.IdentitySubject;

import java.util.Optional;

public interface PlatformAdminRepository {

  void save(PlatformAdmin admin);

  Optional<PlatformAdmin> findBySubject(IdentitySubject subject);
}
