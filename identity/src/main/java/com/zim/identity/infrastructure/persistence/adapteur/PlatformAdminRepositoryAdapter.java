package com.zim.identity.infrastructure.persistence.adapteur;

import com.zim.identity.domain.model.PlatformAdmin;
import com.zim.identity.domain.repository.PlatformAdminRepository;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.PlatformAdminId;
import com.zim.identity.infrastructure.persistence.entity.PlatformAdminEntity;
import com.zim.identity.infrastructure.persistence.repository.SpringDataPlatformAdminRepository;

import java.util.Objects;
import java.util.Optional;

public final class PlatformAdminRepositoryAdapter
    implements PlatformAdminRepository {

  private final SpringDataPlatformAdminRepository repository;

  public PlatformAdminRepositoryAdapter(
      SpringDataPlatformAdminRepository repository
  ) {
    this.repository = Objects.requireNonNull(repository);
  }

  @Override
  public void save(PlatformAdmin admin) {
    repository.saveAndFlush(new PlatformAdminEntity(
        admin.id().value(),
        admin.subject().value(),
        admin.email().value(),
        admin.active(),
        admin.createdAt()
    ));
  }

  @Override
  public Optional<PlatformAdmin> findBySubject(IdentitySubject subject) {
    return repository.findByIdentitySubject(subject.value())
        .map(entity -> new PlatformAdmin(
            new PlatformAdminId(entity.getId()),
            new IdentitySubject(entity.getIdentitySubject()),
            new Email(entity.getEmail()),
            entity.isActive(),
            entity.getCreatedAt()
        ));
  }
}
