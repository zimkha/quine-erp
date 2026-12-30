package com.zim.identity.infrastructure.persistence.repository;

import com.zim.identity.infrastructure.persistence.entity.PlatformAdminEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SpringDataPlatformAdminRepository
    extends JpaRepository<PlatformAdminEntity, UUID> {

  Optional<PlatformAdminEntity> findByIdentitySubject(String identitySubject);
}
