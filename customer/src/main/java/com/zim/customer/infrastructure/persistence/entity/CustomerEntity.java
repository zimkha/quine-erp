package com.zim.customer.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/** The generated search columns are read by queries only. */
@Entity
@Table(name = "customers", schema = "customer")
public class CustomerEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "tenant_id", nullable = false, updatable = false)
  private UUID tenantId;

  @Column(name = "code", nullable = false, updatable = false, length = 30)
  private String code;

  @Column(name = "type", nullable = false, length = 10)
  private String type;

  @Column(name = "name", nullable = false, length = 200)
  private String name;

  @Column(name = "phone", length = 16)
  private String phone;

  @Column(name = "email", length = 254)
  private String email;

  @Column(name = "address", length = 250)
  private String address;

  @Column(name = "city", length = 100)
  private String city;

  @Column(name = "tax_identifier", length = 50)
  private String taxIdentifier;

  @Column(name = "note", length = 1000)
  private String note;

  @Column(name = "status", nullable = false, length = 10)
  private String status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "created_by", nullable = false, updatable = false)
  private UUID createdBy;

  @Column(name = "updated_at")
  private Instant updatedAt;

  @Column(name = "updated_by")
  private UUID updatedBy;

  @Version
  @Column(name = "version", nullable = false)
  private Long version;

  protected CustomerEntity() {
  }

  /** A new row: the version is left null, so that it is inserted as 0. */
  public CustomerEntity(
      UUID id,
      UUID tenantId,
      String code,
      String type,
      String name,
      String phone,
      String email,
      String address,
      String city,
      String taxIdentifier,
      String note,
      String status,
      Instant createdAt,
      UUID createdBy,
      Instant updatedAt,
      UUID updatedBy
  ) {
    this.id = id;
    this.tenantId = tenantId;
    this.code = code;
    this.type = type;
    this.name = name;
    this.phone = phone;
    this.email = email;
    this.address = address;
    this.city = city;
    this.taxIdentifier = taxIdentifier;
    this.note = note;
    this.status = status;
    this.createdAt = createdAt;
    this.createdBy = createdBy;
    this.updatedAt = updatedAt;
    this.updatedBy = updatedBy;
  }

  /** Copies what may change; the identity, the code and the creation stay. */
  public void apply(CustomerEntity changed) {
    type = changed.type;
    name = changed.name;
    phone = changed.phone;
    email = changed.email;
    address = changed.address;
    city = changed.city;
    taxIdentifier = changed.taxIdentifier;
    note = changed.note;
    status = changed.status;
    updatedAt = changed.updatedAt;
    updatedBy = changed.updatedBy;
  }

  public UUID getId() {
    return id;
  }

  public UUID getTenantId() {
    return tenantId;
  }

  public String getCode() {
    return code;
  }

  public String getType() {
    return type;
  }

  public String getName() {
    return name;
  }

  public String getPhone() {
    return phone;
  }

  public String getEmail() {
    return email;
  }

  public String getAddress() {
    return address;
  }

  public String getCity() {
    return city;
  }

  public String getTaxIdentifier() {
    return taxIdentifier;
  }

  public String getNote() {
    return note;
  }

  public String getStatus() {
    return status;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public UUID getCreatedBy() {
    return createdBy;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public UUID getUpdatedBy() {
    return updatedBy;
  }

  public long getVersion() {
    return version == null ? 0 : version;
  }
}
