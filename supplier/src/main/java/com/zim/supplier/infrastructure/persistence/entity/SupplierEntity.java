package com.zim.supplier.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/** The generated search columns are read by queries only. */
@Entity
@Table(name = "suppliers", schema = "supplier")
public class SupplierEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "tenant_id", nullable = false)
  private UUID tenantId;

  @Column(name = "code", nullable = false, length = 30)
  private String code;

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

  @Column(name = "country", length = 100)
  private String country;

  @Column(name = "tax_identifier", length = 50)
  private String taxIdentifier;

  @Column(name = "payment_term_days")
  private Integer paymentTermDays;

  @Column(name = "note", length = 1000)
  private String note;

  @Column(name = "status", nullable = false, length = 10)
  private String status;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "created_by", nullable = false)
  private UUID createdBy;

  @Version
  @Column(name = "version", nullable = false)
  private Long version;

  protected SupplierEntity() {
  }

  /** A new row: the version is left null, so that it is inserted as 0. */
  public SupplierEntity(
      UUID id,
      UUID tenantId,
      String code,
      String name,
      String phone,
      String email,
      String address,
      String city,
      String country,
      String taxIdentifier,
      Integer paymentTermDays,
      String note,
      String status,
      Instant createdAt,
      UUID createdBy
  ) {
    this.id = id;
    this.tenantId = tenantId;
    this.code = code;
    this.name = name;
    this.phone = phone;
    this.email = email;
    this.address = address;
    this.city = city;
    this.country = country;
    this.taxIdentifier = taxIdentifier;
    this.paymentTermDays = paymentTermDays;
    this.note = note;
    this.status = status;
    this.createdAt = createdAt;
    this.createdBy = createdBy;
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

  public String getCountry() {
    return country;
  }

  public Integer getPaymentTermDays() {
    return paymentTermDays;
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

  public long getVersion() {
    return version == null ? 0 : version;
  }
}
