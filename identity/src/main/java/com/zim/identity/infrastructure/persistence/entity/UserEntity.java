package com.zim.identity.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users", schema = "identity")
public class UserEntity {

  @Id
  @Column(name = "id", nullable = false, updatable = false)
  private UUID id;

  @Column(name = "tenant_id", nullable = false, updatable = false)
  private UUID tenantId;

  @Column(name = "email", nullable = false, length = 254)
  private String email;

  @Column(name = "identity_subject", nullable = false, updatable = false,
      length = 255)
  private String identitySubject;

  @Column(name = "role", nullable = false, length = 20)
  private String role;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  /** Written only by the targeted update: saving never revives a user. */
  @Column(name = "active", nullable = false, insertable = false,
      updatable = false)
  private boolean active = true;

  protected UserEntity() {
  }

  public UserEntity(
      UUID id,
      UUID tenantId,
      String email,
      String identitySubject,
      String role,
      Instant createdAt
  ) {
    this.id = id;
    this.tenantId = tenantId;
    this.email = email;
    this.identitySubject = identitySubject;
    this.role = role;
    this.createdAt = createdAt;
  }

  public boolean isActive() {
    return active;
  }

  public UUID getId() {
    return id;
  }

  public UUID getTenantId() {
    return tenantId;
  }

  public String getEmail() {
    return email;
  }

  public String getIdentitySubject() {
    return identitySubject;
  }

  public String getRole() {
    return role;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
