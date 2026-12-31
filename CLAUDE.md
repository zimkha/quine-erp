# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

There is no Maven wrapper (`mvnw`) — use the system `mvn` (≥ 3.9.0, enforced by `maven-enforcer-plugin`) with **Java 21** (enforced as `[21,22)`, i.e. Java 22+ will fail the build).

```bash
# Build everything
mvn clean install

# Build/test a single module (and the modules it depends on)
mvn -pl organization -am clean install

# Run only unit tests (default surefire include patterns: *Test.java, *Tests.java, *TestCase.java)
mvn -pl organization -am test

# Run a single test class (-am builds the upstream modules, whose tests are skipped by the filter)
mvn -pl organization -am test -Dtest=OrganizationTest -Dsurefire.failIfNoSpecifiedTests=false

# Run a single test method
mvn -pl organization -am test -Dtest=OrganizationTest#shouldActivateWhenPending -Dsurefire.failIfNoSpecifiedTests=false
```

**`-am` is required** (or an earlier `mvn install`): `organization` needs `shared` and `web-shared`, and its
tests use the `web-shared` **test-jar** (locale and DTO-guard test support). Without `-am` and without those
artifacts in `~/.m2`, `mvn -pl organization test` fails at dependency resolution.

**Integration tests are not run by `mvn test`.** Classes suffixed `*IT.java` (e.g.
`OrganizationRepositoryAdapterIT`, `OrganizationDatabaseConstraintsIT`) don't match surefire's
default include patterns, and no `maven-failsafe-plugin` is configured in the parent POM. They
must be run explicitly:

```bash
mvn -pl organization -am test -Dtest=OrganizationRepositoryAdapterIT -Dsurefire.failIfNoSpecifiedTests=false
```

These `*IT` tests use **Testcontainers** (`testcontainers-postgresql`) and use the
`OrganizationConfigurationIT` / `PostgresIntegrationTest` support classes — **Docker must be
running** to execute them.

## Architecture

**Modular monolith.** The root `pom.xml` (`packaging=pom`) aggregates one Maven module per
bounded context: `shared`, `web-shared`, `organization`, `identity`, `customer`, `supplier`, `catalog`,
`inventory`, `purchasing`, `sales`, `cash`, `notification`, `reporting`, `bootstrap`.

- **`shared`** is the shared kernel: `AggregateRoot`, `DomainEvent`, `BusinessRule` (+
  `BusinessRuleViolationException`), `DomainException`, `TenantId`, `StoreId`, the tenant and store providers and their exceptions. Every other module depends on it and
  builds its own aggregates/rules on top of these base types.
- **`web-shared`** (package `com.zim.shared.web`) is the shared web component: `ApiErrorResponse`,
  `FieldErrorMessages` (the pinned validation texts), the unscoped `GenericExceptionAdvice` and
  `WebSharedConfiguration`, which a module slice or `bootstrap` imports explicitly (no auto-configuration, so a
  forgotten import fails loudly). It depends on `shared` only, never on a business module. Its test-jar
  (`com.zim.shared.web.testing`: `DefaultLocaleExtension`, `LocaleScenario`, `RequestDtoConstraintGuard`,
  `AdviceAssertions`) is the shared test support. `maven-enforcer-plugin` `bannedDependencies` in each
  module pom forbids `organization` and `identity` from depending on each other.
- **`bootstrap`** is the composition root: a Spring Boot app (`QuineApplication`) that wires the
  business modules (today `organization` and `identity`). Until Keycloak authentication (T11b, see
  `docs/tickets/store-isolation.md`) exists there is no real tenant source: without a profile every tenant-scoped endpoint answers 401 (`FailClosedTenantProvider`).
  The `smoke` profile reads the tenant from an `X-Smoke-Tenant` header and adds a
  `/smoke/organizations/{id}/activate` shortcut, for local runs only (it refuses to start together with any
  profile other than `smoke`, `local`, `dev`, `test` or `docker`):

  ```bash
  # No credential is committed. Export them first (random, local only; or put them in a git-ignored .env):
  export QUINE_DB_PASSWORD=$(openssl rand -hex 16)
  export QUINE_KEYCLOAK_ADMIN_USER=dev-admin
  export QUINE_KEYCLOAK_ADMIN_PASSWORD=$(openssl rand -hex 16)
  export QUINE_KEYCLOAK_PROVISIONER_SECRET=$(openssl rand -hex 16)

  docker compose up -d --build   # Postgres, Keycloak (127.0.0.1:18081) + app with the smoke profile on 127.0.0.1:18080
  # or, with Postgres and Keycloak from compose (same variables, plus):
  export QUINE_KEYCLOAK_URL=http://localhost:18081
  java -jar bootstrap/target/bootstrap-1.0-SNAPSHOT.jar --spring.profiles.active=smoke
  ```

  No variable above has a default, and the app refuses to start without `QUINE_KEYCLOAK_URL` and the
  provisioner secret. Compose publishes on `127.0.0.1` only and stops with the name of any missing variable.
  The dev realm (`docker/keycloak/quine-realm.dev.json`, password grants enabled) is **never imported outside
  development**. Keycloak keeps its realm only in its container, while accounts are linked to database users by
  `sub`: reset both together with `docker compose down -v` (also needed once for `identity` V3, which refuses a
  database that already has users).

  The Postman collection in `docs/postman/` runs against it.
- **`organization`** is the only fully implemented business module and is the reference to
  follow when building out the others (same package layout, same CQRS-ish handler pattern,
  same test layering).
- **`identity`** is implemented as far as T7a/T7c: the `User` aggregate (e-mail, `identity_subject`, one owner
  per tenant), `CreateOwnerHandler` and its own `identity` schema. **Keycloak handles identity** (PO decision,
  reconfirmed 2026-11-29): the home-made login of T7b-1 was removed by T11-0, and T7b-2 is cancelled. Keycloak
  authentication and the real providers come with T11 (`docs/tickets/store-isolation.md`). Passwords live in
  Keycloak only (T7c'): `CreateOwnerHandler` creates the account through the `IdentityProviderAccounts` port (deleted
  again if the transaction does not commit) and stores its `sub`; `ResolveSubjectHandler` gives the user, tenant and
  stores of a `sub`. A Keycloak failure is 503 `IDENTITY_PROVIDER_UNAVAILABLE`. Tests other than the Keycloak ITs use
  an in-memory fake. There is no Spring Security chain yet (only `spring-security-oauth2-jose`, never a
  `spring-boot-starter-security*`). Registration creates the owner (T7c): `POST /api/organizations` takes `ownerEmail` and
  `ownerPassword`, and `OwnerRegistrar` (an `organization` port) is implemented in `bootstrap` over `CreateOwnerHandler`,
  in the registration transaction (all or nothing). See `docs/tickets/identity-T7.md`.
  **Store memberships** (T11a): `StoreMembership` links a user to stores of their own tenant; registration attaches the
  owner to the headquarters, and `AttachUserToStoreHandler` (no endpoint yet) attaches others to an active store.
  `identity` sees stores only through its `StoreDirectory` port, implemented in `bootstrap` over `organization`'s
  `FindTenantStoresHandler`. There is **no cross-schema foreign key** to `organization.stores` (T11-A2).
- The other business modules (`customer`, `supplier`, `catalog`, `inventory`,
  `purchasing`, `sales`, `cash`, `notification`, `reporting`) are scaffolded (POM only, single
  placeholder `Main.java`) and not yet implemented.

### Per-module layering (hexagonal / DDD), e.g. `organization`

```
com.zim.organization
├── domain
│   ├── model        # aggregates (Organization, Store) extending shared AggregateRoot
│   ├── valueobject   # OrganizationId, StoreId, CurrencyCode, ... (records)
│   ├── event         # domain events (OrganizationRegistered, StoreAdded, ...)
│   ├── rule          # one class per BusinessRule (e.g. StoreCodeMustBeUniqueRule)
│   ├── repository     # domain-facing repository interface (port, driven side)
│   └── exception
├── application
│   ├── command       # one record/class per use case input (RegisterOrganizationCommand, ...)
│   ├── handler       # one handler per command, orchestrates the aggregate + ports
│   ├── port          # driven ports the handler depends on (generators, ClockProvider,
│   │                  # DomainEventPublisher) — plain functional interfaces, no Spring here
│   ├── result         # use-case output DTOs
│   └── exception
├── infrastructure
│   ├── persistence
│   │   ├── entity      # JPA entities
│   │   ├── mapper       # entity <-> domain model mapping
│   │   ├── adapteur     # repository port implementations (adapts JPA to domain repository)
│   │   └── repository   # Spring Data JPA repositories
│   ├── event          # DomainEventPublisher implementation
│   └── configuration   # Spring @Configuration / bean wiring for the module
└── presentation
    └── rest
        ├── request / response   # REST DTOs
        └── exception            # the module's own ApiExceptionHandler (ApiErrorResponse is in web-shared)
```

The `domain` layer is framework-free; `application` handlers depend only on domain types and
`port` interfaces (also framework-free); `infrastructure` is where Spring/JPA/Flyway live and
where ports get concrete adapter implementations; `presentation` is the REST boundary and maps
requests to `application` commands.

### Multi-tenancy

Aggregates carry a `TenantId` value object (`com.zim.shared.domain.TenantId` in the shared
kernel, a `UUID` wrapper). Keep this in mind when adding new aggregates/tables in any module — tenant
scoping is a cross-cutting concern of the domain model, not bolted on at the persistence layer.

**Store isolation** is the second level: a user working on one store never sees another store's data, even within
their own tenant. A store aggregate carries `StoreId` and `TenantId`, and every repository read and write takes both.
The full rule and the mandatory cross-store test are in `docs/conventions-store-isolation.md`.

### Database

- **PostgreSQL** + **Flyway**, one migration path per module:
  `<module>/src/main/resources/db/migration/<module>/V*__*.sql` (e.g.
  `organization/src/main/resources/db/migration/organization/V1__create_organization_schema.sql`).
- Each module's Flyway config scopes itself to its own Postgres **schema** (see
  `organization/src/test/resources/application-test.yaml`: `flyway.schemas` /
  `default-schema: organization`) — modules do not share a schema, and entities name their schema
  explicitly (`@Table(schema = "...")`).
- In `bootstrap` each module has its own `Flyway` bean (`FlywayConfiguration`), so each module keeps its
  own `flyway_schema_history` and every module can start at `V1`. A new module adds its pair of beans there.

## Conventions

Followed by `organization`; every new module follows them. Each rule points to the ticket that
explains why. Full list and rationale: `docs/tickets/cross-module-conventions-T6.md`.

**Tenant** (`docs/tickets/tenant-scoping-T1-T4.md`)
- A controller calls `CurrentTenantProvider.currentTenant()` once per request and passes it in the
  command. The tenant never comes from the path, query, body or a header; no request DTO has a
  `tenantId`; tenant-scoped responses don't echo it (registration generates it and returns it).
- Another tenant's aggregate looks exactly like a missing one: the same 404, never 409 or 403.
- Providers fail closed (`TenantNotResolvedException`, 401). The only production default is
  `FailClosedTenantProvider` in `bootstrap` (`!smoke` profile; `smoke` swaps in a local-only
  `SmokeTenantProvider`), removed in T11c-2, when Keycloak authentication lands. Modules ship no default of their own.
- Tenant-scoped endpoints get their own controller; the public one (register) never injects the provider.

**Store** (`docs/conventions-store-isolation.md`)
- Each new aggregate is classified store or tenant, each new endpoint public, user-scoped, tenant-scoped or
  store-scoped.
- A store-scoped controller calls `currentTenant()` then `CurrentStoreProvider.currentStore()`. No module reads
  `X-Store-Id` itself. No default store, even with only one.
- Errors: 400 `STORE_NOT_SELECTED` (header absent or not a UUID), 404 `STORE_NOT_FOUND` (unknown, inactive or not
  accessible, all identical). Tenant-scoped endpoints ignore the header.
- Until T11c-2, `bootstrap` provides stand-ins: `FailClosedStoreProvider` (401) and, under `smoke`,
  `SmokeStoreProvider` (checks `X-Store-Id` against the smoke tenant's active stores).

**Errors** (`docs/tickets/endpoints-T5.md`, shared contract)
- Step order: request validation (400), tenant (401), then in the handler: ownership (404), value
  objects (422), business rules (409). Body: `ApiErrorResponse {code, message, timestamp}`.
- `message` is developer-facing English. Clients branch on `code` only; `Accept-Language` is ignored.
- A repeat of a state-changing action returns `<ENTITY>_ALREADY_<STATE>` (e.g.
  `ORGANIZATION_ALREADY_CLOSED`, `STORE_ALREADY_INACTIVE`, `STORE_IS_ALREADY_HEADQUARTERS`): target state
  reached. `..._ALREADY_EXISTS` is a real duplicate conflict. `..._CANNOT_BE_...` means refused from the
  current status. No endpoint is a silent no-op.
- Family `ORGANIZATION_<STATE>` (`ORGANIZATION_PENDING_VALIDATION`, `ORGANIZATION_SUSPENDED`): a tenant action
  refused because of the current state, never "target reached" (not in the "already" list). Closure only from `ACTIVE`.
- `ApiErrorResponse` and the generic handlers (validation, malformed body, 401, `BusinessRuleViolationException`,
  `DomainException`, `CONCURRENT_MODIFICATION`, `DATA_INTEGRITY_VIOLATION`) live once in `web-shared`
  (`docs/tickets/web-shared-T7b-0.md`), never copied. The generic advice is unscoped and `@Order(AdviceOrder.GENERIC)`.
- A module advice is scoped with `basePackageClasses`, annotated `@Order(AdviceOrder.MODULE)` (on the class),
  and handles only the exceptions its module owns, so each exception type has exactly one advice (the first
  advice with a matching handler wins, even over a more specific one later). Every slice or IT that imports a
  controller also imports `WebSharedConfiguration`, and `bootstrap` imports it once.

**Validation messages** (`docs/tickets/validation-message-locale.md`)
- Build each message from the constraint type with the pinned texts, never `getDefaultMessage()` or
  default-locale formatting. No `ValidationMessages.properties`.
- DTOs may use only constraints with a pinned text, no class-level ones, enforced by a guard test per
  module (model: `RequestDtoConstraintGuardTest`).

**Wiring and migrations**
- `bootstrap` wires modules by hand in `QuineApplication` (`@Import`, `@EntityScan`,
  `@EnableJpaRepositories`); a module not added there silently doesn't load.
- A V3-style migration (column, backfill and constraint in one transaction) is acceptable only while no
  deployed database exists; after that follow `docs/conventions-migrations.md`.

**Deferred:** ArchUnit rules (separate ticket T7b-0b). The shared validation-message helper and the shared web
component for the error contract are done: `web-shared` (T7b-0).

## Stack

- Java 21, Spring Boot 4.1.0 (via `spring-boot-dependencies` BOM in the parent POM)
- PostgreSQL, Flyway (`flyway-database-postgresql`)
- JUnit 6, AssertJ, Testcontainers (`testcontainers-postgresql`) for tests

## Workflow development

1. The BA writes/refines the tickets (user stories, acceptance criteria)
2. The Architect validates the ticket's technical design before implementation
3. The Developer implements the ticket
4. The Lead Developer reviews the code before merging

## Code Style

- Use 2 space for indentation
- All API routest start /api

## Security

- Credentials (passwords, API keys, tokens, secrets, connection strings with embedded passwords, private
  keys) must never be written in files that will be committed. Use environment variables or untracked
  local files (git-ignored) instead. This applies to every session.