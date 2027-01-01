package com.zim.identity.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.Modifying;
import java.util.Collection;
import java.util.List;
import com.zim.identity.infrastructure.persistence.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SpringDataUserRepository
    extends JpaRepository<UserEntity, UUID>,
    JpaSpecificationExecutor<UserEntity> {

  /**
   * The unique index is on {@code lower(email)}, so the comparison is on
   * {@code lower(e.email)} to be served by it (registration is public and
   * unauthenticated: a sequential scan there would be a cheap way to load the
   * database). The
   * parameter is already normalized (see {@code Email}).
   */
  @Query("select count(e) > 0 from UserEntity e where lower(e.email) = :email")
  boolean existsByEmail(@Param("email") String email);

  List<UserEntity> findByTenantIdInAndRole(
      Collection<UUID> tenantIds, String role);

  /** A deactivated user is nobody: their token opens nothing. */
  @Query("select e from UserEntity e "
      + "where e.identitySubject = :subject and e.active = true")
  Optional<UserEntity> findActiveByIdentitySubject(
      @Param("subject") String subject);

  Optional<UserEntity> findByTenantIdAndId(UUID tenantId, UUID id);

  @Modifying
  @Query("update UserEntity e set e.active = :active "
      + "where e.tenantId = :tenantId and e.id = :id and e.active <> :active")
  int updateActive(
      @Param("tenantId") UUID tenantId,
      @Param("id") UUID id,
      @Param("active") boolean active);

  @Modifying
  @Query("update UserEntity e set e.role = :role "
      + "where e.tenantId = :tenantId and e.id = :id and e.role <> :role")
  int updateRole(
      @Param("tenantId") UUID tenantId,
      @Param("id") UUID id,
      @Param("role") String role);

  boolean existsByTenantIdAndId(UUID tenantId, UUID id);

  boolean existsByTenantIdAndRole(UUID tenantId, String role);

  @Query("select e from UserEntity e where lower(e.email) = :email")
  Optional<UserEntity> findByEmail(@Param("email") String email);
}
