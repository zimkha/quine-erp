package com.zim.identity.infrastructure.persistence;

import org.springframework.transaction.annotation.Transactional;
import com.zim.identity.domain.model.User;
import com.zim.identity.domain.valueobject.Email;
import com.zim.identity.domain.valueobject.IdentitySubject;
import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.domain.valueobject.UserId;
import com.zim.identity.infrastructure.persistence.adapteur.UserRepositoryAdapter;
import com.zim.identity.infrastructure.persistence.mapper.UserPersistenceMapper;
import com.zim.identity.infrastructure.persistence.repository.SpringDataUserRepository;
import com.zim.identity.infrastructure.persistence.support.PostgresIntegrationTest;
import com.zim.shared.domain.BusinessRuleViolationException;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserRepositoryAdapterIT extends PostgresIntegrationTest {

  private static final Instant NOW = Instant.parse("2026-10-02T10:00:00Z");

  @Autowired
  SpringDataUserRepository springDataRepository;

  @Autowired
  JdbcTemplate jdbcTemplate;

  UserRepositoryAdapter repository;

  @BeforeEach
  void setUp() {
    repository = new UserRepositoryAdapter(
        springDataRepository,
        new UserPersistenceMapper()
    );
  }

  @Test
  void shouldSaveAndReadBackAnOwner() {
    TenantId tenant = TenantId.generate();
    String email = unique("awa");

    repository.save(owner(tenant, email));

    User found = repository.findByEmail(new Email(email)).orElseThrow();
    assertThat(found.tenantId()).isEqualTo(tenant);
    assertThat(found.isOwner()).isTrue();
    assertThat(found.email()).isEqualTo(new Email(email));
    assertThat(repository.findBySubject(found.subject()))
        .get().extracting(User::id).isEqualTo(found.id());
    assertThat(repository.findBySubject(new IdentitySubject("unknown")))
        .isEmpty();
    assertThat(found.createdAt()).isEqualTo(NOW);
  }

  @Test
  @Transactional
  void shouldUpdateOneColumnWithinTheTenantOnly() {
    TenantId tenant = TenantId.generate();
    String email = unique("member");
    User member = member(tenant, email);
    repository.save(member);
    UUID id = member.id().value();
    UUID other = TenantId.generate().value();

    assertThat(springDataRepository.updateActive(other, id, false)).isZero();
    assertThat(springDataRepository.updateRole(other, id, "MANAGER")).isZero();
    assertThat(springDataRepository.updateActive(tenant.value(), id, false))
        .isEqualTo(1);
    assertThat(springDataRepository.updateActive(tenant.value(), id, false))
        .isZero();
    assertThat(repository.findBySubject(member.subject())).isEmpty();

    // Saving an account never brings it back.
    repository.save(member);
    assertThat(repository.findBySubject(member.subject())).isEmpty();
  }

  @Test
  void shouldFindNothingForAnUnknownEmail() {
    assertThat(repository.findByEmail(new Email(unique("nobody")))).isEmpty();
  }

  @Test
  void shouldReportExistingEmailsAndOwners() {
    TenantId tenant = TenantId.generate();
    String email = unique("moussa");
    repository.save(owner(tenant, email));

    assertThat(repository.existsByEmail(new Email(email))).isTrue();
    assertThat(repository.existsByEmail(new Email(unique("other")))).isFalse();
    assertThat(repository.existsOwnerByTenantId(tenant)).isTrue();
    assertThat(repository.existsOwnerByTenantId(TenantId.generate())).isFalse();
  }

  @Test
  void shouldTranslateADuplicateEmailIntoTheDomainRule() {
    String email = unique("dup");
    repository.save(owner(TenantId.generate(), email));

    assertThatThrownBy(
        () -> repository.save(owner(TenantId.generate(), email))
    )
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code")
        .isEqualTo("EMAIL_ALREADY_EXISTS");
  }

  @Test
  void shouldTranslateASecondOwnerOfATenantIntoTheDomainRule() {
    TenantId tenant = TenantId.generate();
    repository.save(owner(tenant, unique("first")));

    assertThatThrownBy(() -> repository.save(owner(tenant, unique("second"))))
        .isInstanceOf(BusinessRuleViolationException.class)
        .extracting("code")
        .isEqualTo("TENANT_ALREADY_HAS_OWNER");
  }

  @Test
  void shouldAllowSeveralNonOwnersInTheSameTenant() {
    TenantId tenant = TenantId.generate();
    repository.save(owner(tenant, unique("owner")));

    repository.save(member(tenant, unique("member1")));
    repository.save(member(tenant, unique("member2")));

    assertThat(count(tenant)).isEqualTo(3);
  }

  @Test
  void shouldRejectAnEmailThatIsNotNormalizedAtTheDatabaseLevel() {
    assertThatThrownBy(() -> insertRaw("Upper@Case.com", "sub-upper"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  /** A subject belongs to one user, even for a write outside the domain. */
  @Test
  void shouldRejectASecondUserWithTheSameSubjectAtTheDatabaseLevel() {
    String subject = UUID.randomUUID().toString();
    insertRaw(unique("first"), subject);

    assertThatThrownBy(() -> insertRaw(unique("second"), subject))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("uk_users_identity_subject");
  }

  @Test
  void shouldFindAndDetectAnEmailWhateverTheCaseItIsGivenIn() {
    String email = unique("camel");
    repository.save(owner(TenantId.generate(), email));

    String shouted = email.toUpperCase(java.util.Locale.ROOT);
    assertThat(repository.findByEmail(new Email("  " + shouted + " "))).isPresent();
    assertThat(repository.existsByEmail(new Email(shouted))).isTrue();
  }

  /**
   * Registration is public and unauthenticated, so the lookup must use the unique index on
   * lower(email): with enough rows the planner picks it, which it cannot do
   * for a comparison on the bare column.
   */
  @Test
  void shouldServeTheEmailLookupFromTheLowerEmailIndex() {
    jdbcTemplate.update(
        "INSERT INTO identity.users "
            + "(id, tenant_id, email, identity_subject, role, created_at) "
            + "SELECT gen_random_uuid(), gen_random_uuid(), "
            + "'bulk-' || g || '@example.com', 'bulk-' || g, 'STAFF', now() "
            + "FROM generate_series(1, 5000) g"
    );
    jdbcTemplate.execute("ANALYZE identity.users");

    java.util.List<String> lookup = jdbcTemplate.queryForList(
        "EXPLAIN SELECT * FROM identity.users WHERE lower(email) = ?",
        String.class, "bulk-42@example.com"
    );
    java.util.List<String> bareColumn = jdbcTemplate.queryForList(
        "EXPLAIN SELECT * FROM identity.users WHERE email = ?",
        String.class, "bulk-42@example.com"
    );

    assertThat(String.join("\n", lookup)).contains("uk_users_email");
    assertThat(String.join("\n", bareColumn)).contains("Seq Scan");
    assertThat(repository.findByEmail(new Email("BULK-42@example.com"))).isPresent();
  }

  private void insertRaw(String email, String subject) {
    jdbcTemplate.update(
        "INSERT INTO identity.users "
            + "(id, tenant_id, email, identity_subject, role, created_at) "
            + "VALUES (?, ?, ?, ?, 'STAFF', now())",
        UUID.randomUUID(), UUID.randomUUID(), email, subject
    );
  }

  private int count(TenantId tenant) {
    return jdbcTemplate.queryForObject(
        "SELECT count(*) FROM identity.users WHERE tenant_id = ?",
        Integer.class,
        tenant.value()
    );
  }

  private static String unique(String prefix) {
    return prefix + "-" + UUID.randomUUID() + "@example.com";
  }

  private static User owner(TenantId tenant, String email) {
    return User.createOwner(
        UserId.generate(), tenant, new Email(email),
        new IdentitySubject(UUID.randomUUID().toString()), NOW
    );
  }

  private static User member(TenantId tenant, String email) {
    return User.restore(
        UserId.generate(), tenant, new Email(email),
        new IdentitySubject(UUID.randomUUID().toString()), Role.STAFF, NOW
    );
  }
}
