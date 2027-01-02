package com.zim.supplier.domain.model;

import com.zim.supplier.domain.event.SupplierCreated;
import com.zim.supplier.domain.valueobject.SupplierCode;
import com.zim.supplier.domain.valueobject.SupplierId;
import com.zim.shared.actor.ActorId;
import com.zim.shared.domain.AggregateRoot;
import com.zim.shared.domain.TenantId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Someone a tenant buys from, known to all its stores. It carries no balance
 * and no activity: those belong to stores and come later.
 */
public final class Supplier extends AggregateRoot {

  private final SupplierId id;
  private final TenantId tenantId;
  private final SupplierCode code;
  private final SupplierDetails details;
  private final SupplierStatus status;
  private final Instant createdAt;
  private final ActorId createdBy;
  private final long version;

  private Supplier(
      SupplierId id, TenantId tenantId, SupplierCode code,
      SupplierDetails details, SupplierStatus status, Instant createdAt,
      ActorId createdBy, long version
  ) {
    this.id = Objects.requireNonNull(id);
    this.tenantId = Objects.requireNonNull(tenantId);
    this.code = Objects.requireNonNull(code);
    this.details = Objects.requireNonNull(details);
    this.status = Objects.requireNonNull(status);
    this.createdAt = Objects.requireNonNull(createdAt);
    this.createdBy = Objects.requireNonNull(createdBy);
    this.version = version;
  }

  public static Supplier create(
      SupplierId id, TenantId tenantId, SupplierCode code,
      SupplierDetails details, ActorId createdBy, UUID eventId,
      Instant createdAt
  ) {
    Supplier supplier = new Supplier(id, tenantId, code, details,
        SupplierStatus.ACTIVE, createdAt, createdBy, 0);
    supplier.registerEvent(new SupplierCreated(
        eventId, id, tenantId, code, createdAt));
    return supplier;
  }

  /** Rebuilds a stored supplier: records no event. */
  public static Supplier reconstitute(
      SupplierId id, TenantId tenantId, SupplierCode code,
      SupplierDetails details, SupplierStatus status, Instant createdAt,
      ActorId createdBy, long version
  ) {
    return new Supplier(
        id, tenantId, code, details, status, createdAt, createdBy, version);
  }

  public SupplierId id() {
    return id;
  }

  public TenantId tenantId() {
    return tenantId;
  }

  public SupplierCode code() {
    return code;
  }

  public SupplierDetails details() {
    return details;
  }

  public SupplierStatus status() {
    return status;
  }

  public Instant createdAt() {
    return createdAt;
  }

  public ActorId createdBy() {
    return createdBy;
  }

  public long version() {
    return version;
  }
}
