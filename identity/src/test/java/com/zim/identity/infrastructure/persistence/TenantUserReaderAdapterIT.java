package com.zim.identity.infrastructure.persistence;

import com.zim.identity.application.query.ListUsersQuery;
import com.zim.identity.application.query.ListUsersQuery.Paging;
import com.zim.identity.application.result.TenantUserResult;
import com.zim.identity.application.result.UserPage;
import com.zim.identity.domain.valueobject.Role;
import com.zim.identity.infrastructure.persistence.adapteur.TenantUserReaderAdapter;
import com.zim.identity.infrastructure.persistence.repository.SpringDataStoreMembershipRepository;
import com.zim.identity.infrastructure.persistence.repository.SpringDataUserRepository;
import com.zim.identity.infrastructure.persistence.support.PostgresIntegrationTest;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TenantUserReaderAdapterIT extends PostgresIntegrationTest {

  private static final Instant START = Instant.parse("2026-10-02T10:00:00Z");

  @Autowired
  SpringDataUserRepository users;

  @Autowired
  SpringDataStoreMembershipRepository memberships;

  @Autowired
  JdbcTemplate jdbc;

  private final TenantId tenant = TenantId.generate();
  private final TenantId other = TenantId.generate();
  private final UUID storeOne = UUID.randomUUID();
  private final UUID storeTwo = UUID.randomUUID();
  private final UUID foreignStore = UUID.randomUUID();
  /** Unique by test: the e-mail index spans all tenants. */
  private final String domain = "@" + UUID.randomUUID() + ".example.com";

  private TenantUserReaderAdapter reader;

  @BeforeEach
  void setUp() {
    reader = new TenantUserReaderAdapter(users, memberships);
    // Not inserted in the expected order: only the sort gives it.
    UUID staff = user(tenant, "a_b", "STAFF", 2);
    UUID owner = user(tenant, "owner", "OWNER", 0);
    UUID diop = user(tenant, "awa.diop", "MANAGER", 1);
    jdbc.update("UPDATE identity.users SET active = false WHERE id = ?", staff);
    attach(tenant, owner, storeOne, 1);
    attach(tenant, diop, storeOne, 1);
    attach(tenant, diop, storeTwo, 2);
    attach(tenant, staff, storeTwo, 1);
    UUID foreigner = user(other, "moussa", "STAFF", 0);
    attach(other, foreigner, foreignStore, 1);
  }

  @Test
  void shouldListEveryUserOfTheTenantOldestFirstWithAllTheirStores() {
    UserPage all = find(null, null, null, null, null);

    assertThat(names(all)).containsExactly("owner", "awa.diop", "a_b");
    assertThat(all.page()).isZero();
    assertThat(all.size()).isEqualTo(3);
    assertThat(all.totalElements()).isEqualTo(3);
    assertThat(all.items().get(1).storeIds())
        .containsExactly(storeOne, storeTwo);
  }

  @Test
  void shouldSearchTheEmailAsOrdinaryText() {
    assertThat(names(find("D\u00cfOP", null, null, null, null)))
        .containsExactly("awa.diop");
    assertThat(names(find("_", null, null, null, null)))
        .containsExactly("a_b");
    assertThat(names(find("%", null, null, null, null))).isEmpty();
    assertThat(find("\u0301", null, null, null, null).totalElements()).isZero();
    assertThat(find("\u0301", null, null, null, new Paging(2, 5)).size())
        .isEqualTo(5);
    // Only the other tenant has this one.
    assertThat(names(find("moussa", null, null, null, null))).isEmpty();
  }

  @Test
  void shouldFilterByRoleStateAndStore() {
    assertThat(names(find(null, Role.MANAGER, null, null, null)))
        .containsExactly("awa.diop");
    assertThat(names(find(null, null, false, null, null)))
        .containsExactly("a_b");
    assertThat(names(find(null, null, true, null, null)))
        .containsExactly("owner", "awa.diop");

    UserPage attached = find(null, null, null, storeTwo, null);
    assertThat(names(attached)).containsExactly("awa.diop", "a_b");
    // The filter does not narrow the stores of an item.
    assertThat(attached.items().get(0).storeIds())
        .containsExactly(storeOne, storeTwo);

    assertThat(names(find("a", Role.STAFF, false, storeTwo, null)))
        .containsExactly("a_b");
    assertThat(names(find(null, Role.OWNER, null, storeTwo, null))).isEmpty();
  }

  @Test
  void shouldCountOnlyTheFilteredUsersOfAPage() {
    // A full page: only then is the count query run.
    UserPage first = find(null, null, null, storeTwo, new Paging(0, 1));

    assertThat(names(first)).containsExactly("awa.diop");
    assertThat(first.totalElements()).isEqualTo(2);
  }

  @Test
  void shouldAnswerTheSameForAnUnknownAndAForeignStore() {
    assertThat(find(null, null, null, UUID.randomUUID(), null))
        .isEqualTo(find(null, null, null, foreignStore, null))
        .isEqualTo(new UserPage(List.of(), 0, 0, 0));
  }

  @Test
  void shouldPageWithoutDuplicateNorGapEvenWhenDatesAreEqual() {
    TenantId crowd = TenantId.generate();
    for (int i = 0; i < 101; i++) {
      user(crowd, "user" + i, "STAFF", 0);
    }

    UserPage whole = reader.find(
        new ListUsersQuery(crowd, null, null, null, null, null));
    assertThat(whole.items()).hasSize(101);
    assertThat(whole.size()).isEqualTo(101);
    // Equal dates: the database's order of ids decides.
    assertThat(whole.items()).extracting(TenantUserResult::userId)
        .containsExactlyElementsOf(jdbc.queryForList(
            "SELECT id FROM identity.users WHERE tenant_id = ? ORDER BY id",
            UUID.class, crowd.value()));

    List<TenantUserResult> paged = new ArrayList<>();
    for (int page = 0; page < 3; page++) {
      UserPage found = reader.find(new ListUsersQuery(
          crowd, null, null, null, null, new Paging(page, 50)));
      assertThat(found.size()).isEqualTo(50);
      assertThat(found.totalElements()).isEqualTo(101);
      paged.addAll(found.items());
    }
    assertThat(paged).isEqualTo(whole.items());

    UserPage beyond = reader.find(new ListUsersQuery(
        crowd, null, null, null, null, new Paging(9, 50)));
    assertThat(beyond.items()).isEmpty();
    assertThat(beyond.totalElements()).isEqualTo(101);
  }

  private UserPage find(
      String text, Role role, Boolean active, UUID store, Paging paging
  ) {
    return reader.find(new ListUsersQuery(tenant, text, role, active,
        store == null ? null : new StoreId(store), paging));
  }

  private List<String> names(UserPage page) {
    return page.items().stream()
        .map(user -> user.email().replace(domain, ""))
        .toList();
  }

  private UUID user(TenantId owner, String name, String role, int minutes) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO identity.users "
            + "(id, tenant_id, email, identity_subject, role, created_at) "
            + "VALUES (?, ?, ?, ?, ?, ?)",
        id, owner.value(), name + domain, id.toString(), role, at(minutes));
    return id;
  }

  private void attach(TenantId owner, UUID user, UUID store, int minutes) {
    jdbc.update(
        "INSERT INTO identity.store_memberships "
            + "(id, user_id, tenant_id, store_id, attached_at) "
            + "VALUES (?, ?, ?, ?, ?)",
        UUID.randomUUID(), user, owner.value(), store, at(minutes));
  }

  private static Object at(int minutes) {
    return START.plusSeconds(60L * minutes).atOffset(ZoneOffset.UTC);
  }
}
