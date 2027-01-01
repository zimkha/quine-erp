package com.zim.customer.infrastructure.persistence.adapteur;

import com.zim.customer.application.port.CustomerCodeSequence;
import com.zim.shared.domain.TenantId;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Objects;

/**
 * One counter row per tenant, locked until the transaction ends: creations of
 * a tenant queue up, and a rollback gives the number back.
 */
public class CustomerCodeSequenceAdapter implements CustomerCodeSequence {

  private final JdbcTemplate jdbc;

  public CustomerCodeSequenceAdapter(JdbcTemplate jdbc) {
    this.jdbc = Objects.requireNonNull(jdbc);
  }

  @Override
  public long next(TenantId tenantId) {
    return Objects.requireNonNull(jdbc.queryForObject(
        "INSERT INTO customer.customer_code_counters AS c "
            + "(tenant_id, last_number) VALUES (?, 1) "
            + "ON CONFLICT (tenant_id) "
            + "DO UPDATE SET last_number = c.last_number + 1 "
            + "RETURNING last_number",
        Long.class, tenantId.value()));
  }
}
