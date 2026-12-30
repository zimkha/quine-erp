package com.zim.identity.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "platform_admins", schema = "identity")
public class PlatformAdminEntity {

  @Id
  @Column(name = "id", nullable = false, updatable = false)
  private UUID id;

  @Column(name = "identity_subject", nullable = false, updatable = false,
      length = 255)
  private String identitySubject;

  @Column(name = "email", nullable = false, length = 254)
  private String email;

  @Column(name = "active", nullable = false)
  private boolean active;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected PlatformAdminEntity() {
  }

  public PlatformAdminEntity(
      UUID id,
      String identitySubject,
      String email,
      boolean active,
      Instant createdAt
  ) {
    this.id = id;
    this.identitySubject = identitySubject;
    this.email = email;
    this.active = active;
    this.createdAt = createdAt;
  }

  public UUID getId() {
    return id;
  }

  public String getIdentitySubject() {
    return identitySubject;
  }

  public String getEmail() {
    return email;
  }

  public boolean isActive() {
    return active;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
