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
  `BusinessRuleViolationException`), `DomainException`, `TenantId`, `StoreId`, the tenant and store providers and their exceptions. Text rules, phone numbers and e-mail addresses used by several
  modules are in `com.zim.shared.value`. Every other module depends on it and
  builds its own aggregates/rules on top of these base types.
- **`web-shared`** (package `com.zim.shared.web`) is the shared web component: `ApiErrorResponse`,
  `FieldErrorMessages` (the pinned validation texts), the unscoped `GenericExceptionAdvice` and
  `WebSharedConfiguration`, which a module slice or `bootstrap` imports explicitly (no auto-configuration, so a
  forgotten import fails loudly). It depends on `shared` only, never on a business module. Its test-jar
  (`com.zim.shared.web.testing`: `DefaultLocaleExtension`, `LocaleScenario`, `RequestDtoConstraintGuard`,
  `AdviceAssertions`) is the shared test support. `maven-enforcer-plugin` `bannedDependencies` in each
  module pom forbids `organization`, `identity`, `catalog`, `customer` and `supplier` from depending on each other.
  `InvalidQueryParameterException` (400) and `QueryParameters`, for hand-read query parameters, live there.
- **`bootstrap`** is the composition root: a Spring Boot app (`QuineApplication`) that wires the
  business modules (today `organization`, `identity`, `catalog`, `customer` and `supplier`) and holds the security chains (see **Authentication** below).

  ```bash
  # No credential is committed. Export them first (random, local only; or put them in a git-ignored .env):
  export QUINE_DB_PASSWORD=$(openssl rand -hex 16)
  export QUINE_KEYCLOAK_ADMIN_USER=dev-admin
  export QUINE_KEYCLOAK_ADMIN_PASSWORD=$(openssl rand -hex 16)
  export QUINE_KEYCLOAK_PROVISIONER_SECRET=$(openssl rand -hex 16)
  export QUINE_PLATFORM_ADMIN_PASSWORD=$(openssl rand -hex 16)   # admin@quine.local, dev realm

  docker compose up -d --build   # Postgres, Keycloak (127.0.0.1:18081) and the app (127.0.0.1:18080)
  ```

  No variable above has a default. Running the jar outside compose also needs `QUINE_KEYCLOAK_URL`,
  `QUINE_OIDC_ISSUER_URI`, `QUINE_OIDC_JWK_SET_URI` and the two `QUINE_PLATFORM_OIDC_*` twins (values in
  `docker-compose.yml`); the app refuses to start without them. Compose publishes on `127.0.0.1` only.
  The dev realms (`docker/keycloak/*.dev.json`, password grants enabled) are **never imported outside
  development**. Keycloak keeps its realms only in its container, while accounts are linked to database users by
  `sub`: reset both together with `docker compose down -v` (also needed once for `identity` V3, which refuses a
  database that already has users).

  The Postman collection in `docs/postman/` runs against it (see its description).
- **`organization`** is the most complete business module and is the reference to
  follow when building out the others (same package layout, same CQRS-ish handler pattern,
  same test layering).
- **`identity`** holds users (e-mail, `identity_subject`, role, one owner per tenant), their store memberships,
  platform administrators, and its own `identity` schema. Passwords live in Keycloak only: accounts are created
  through the `IdentityProviderAccounts` port (deleted again if the transaction does not commit; a Keycloak failure
  is 503 `IDENTITY_PROVIDER_UNAVAILABLE`). Registration creates the owner in the registration transaction;
  `POST /api/users` lets the owner add `MANAGER` and `STAFF` users, `POST /api/users/{id}/stores` attaches them,
  `GET /api/users` lists the tenant's users with their stores (owner only); it takes `q` (e-mail,
  ignoring case and accents), `role`, `active` and `storeId` (users attached to that store). The owner changes a role
  (`PUT /api/users/{id}/role`) and deactivates or reactivates an account; the owner's own account is untouchable. A
  deactivated user is refused from the next request (401), cannot be attached to a store, and keeps their Keycloak
  account. `GET /api/me` and `/api/me/stores` are user-scoped. `identity` sees stores only through its
  `StoreDirectory` port, implemented in `bootstrap`. There is **no cross-schema foreign key** to `organization.stores` (T11-A2).
- **`catalog`** holds the tenant's products (common to all its stores), in its own `catalog` schema:
  `POST`/`GET /api/products` and `GET /api/products/{id}` (`OWNER`, `MANAGER`), only while the organization is
  `ACTIVE` (its `TenantActivity` port, implemented in `bootstrap`). The SKU is unique per tenant and immutable.
  `PUT /api/products/{id}`, `POST .../deactivation` and `.../reactivation`; the list takes `q` (SKU or name,
  ignoring case and accents, through the SQL function `catalog.search_key`), `status` and `unit`.
  `POST /api/products/imports` and `.../preview` create products in bulk from a CSV (`multipart/form-data`, part
  `file`; UTF-8, at most 5 000 rows and 5 MB): all or nothing, existing SKUs skipped (`docs/tickets/catalog-C8.md`).
  Next slices: `docs/tickets/catalog-C1.md`.
- **`customer`** holds the tenant's customers (common to all its stores), in its own `customer` schema:
  `POST`/`GET /api/customers` and `GET /api/customers/{id}` (`OWNER`, `MANAGER`), only while the organization is
  `ACTIVE`. The code is unique per tenant, generated (`CLI-000001`, a prefix users may not type) or entered. The
  phone number requires its country code and is unique per tenant. The list takes `q`, `status`, `type` and `city`.
  `PUT /api/customers/{id}` replaces the record (an optional field left out is cleared; `type` and `version` are
  required; the code never changes), `POST .../deactivation` and `.../reactivation`. Who last changed a customer,
  and when, is stored and not returned.
  Roadmap: `docs/tickets/customer-supplier-overview.md`.
- **`supplier`** holds the tenant's suppliers (common to all its stores), in its own `supplier` schema:
  `POST`/`GET /api/suppliers` and `GET /api/suppliers/{id}` (`OWNER`, `MANAGER`), only while the organization is
  `ACTIVE`. The code is unique per tenant, generated (`FOU-000001`, reserved prefix) or entered. The phone number
  requires its country code and is unique per tenant among suppliers. The payment term is a whole number of days,
  0 to 365. The list takes `q`, `status` and `city` (`docs/tickets/sup-1.md`).
- The other business modules (`inventory`,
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
- Providers fail closed (`TenantNotResolvedException`, 401). They read the authenticated user
  (`IdentityCurrentTenantProvider`, `IdentityCurrentStoreProvider`). Modules ship no default of their own.
- Tenant-scoped endpoints get their own controller; the public one (register) never injects the provider.

**Store** (`docs/conventions-store-isolation.md`)
- Each new aggregate is classified store or tenant, each new endpoint public, user-scoped, tenant-scoped or
  store-scoped.
- A store-scoped controller calls `currentTenant()` then `CurrentStoreProvider.currentStore()`. No module reads
  `X-Store-Id` itself. No default store, even with only one.
- Errors: 400 `STORE_NOT_SELECTED` (header absent or not a UUID), 404 `STORE_NOT_FOUND` (unknown, inactive or not
  accessible, all identical). Tenant-scoped endpoints ignore the header.
- `X-Store-Id` is granted only for an active store the user is attached to, the owner included.

**Authentication and authorization** (`docs/tickets/store-isolation.md`)
- Keycloak authenticates; **only `sub` is read from a token**. Tenant, stores and role come from the database on
  every request, so a change applies to the next one. Never read a role or tenant claim.
- `bootstrap/security/SecurityConfiguration` is the only place that says who may call what. `spring-boot-starter-*`
  security dependencies stay in `bootstrap`. A new route is refused to all but `OWNER` until listed there.
- Roles: `OWNER` (everything), `MANAGER` (every store of the tenant, attached or not), `STAFF` (their own `/api/me`).
  Users are created, attached, deactivated, reactivated and re-roled only while the organization is `ACTIVE` (`ORGANIZATION_<STATE>` otherwise). Refusals: 401
  `TENANT_NOT_RESOLVED` (no, bad or unknown token), 403 `ACCESS_DENIED` (role), in the standard body.
- `/api/platform/**` is a separate chain and Keycloak realm (`quine-platform`): 401 `AUTHENTICATION_REQUIRED`;
  an admin is a row of `identity.platform_admins`, declared at start-up with `QUINE_PLATFORM_BOOTSTRAP_SUBJECT`
  and `_EMAIL`. Only the platform activates, suspends, reinstates and rejects organizations
  (`TenantActivationController` is not loaded). Each of these actions writes `organization.platform_audit_log`
  (append only) in the same transaction; suspension and rejection require a reason, which is never logged.
  `REJECTED` is final and releases the legal name. `GET /api/organization` (`OWNER`, `MANAGER`) answers whatever
  the status. The platform also reads one organization, deactivates and reactivates its stores (audited, same
  domain rules as the tenant; only the platform can reactivate) and searches the list (`q`, `countsByStatus`).

**Errors** (`docs/tickets/endpoints-T5.md`, shared contract)
- A resource two users can edit exposes `version` in every response; the replacing `PUT` sends it back in the body
  (`@NotNull Long version`, no `ETag`/`If-Match`). The aggregate refuses a stale one with 409
  `CONCURRENT_MODIFICATION`; JPA `@Version` covers concurrent writes. State actions take no version
  and increment it (`docs/tickets/catalog-C2.md`).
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

**Uploads** (`docs/tickets/catalog-C8.md`)
- Limits are in `bootstrap`'s `application.yaml` and apply to every upload. The generic advice answers 413
  `IMPORT_FILE_TOO_LARGE` and 400 `VALIDATION_FAILED` for a broken multipart request (no module advice can see
  them). `IMPORT_HAS_INVALID_ROWS` is the one error body with an extra field, `errors`.

**Lists**
- Every endpoint returning a list is paginated: `page` and `size` (default 0 and 20, at most 100), response
  `{items, page, size, totalElements}`, parameters read with `QueryParameters` (`web-shared`).
- Business lists (catalog, stock, sales, cash, suppliers, customers, and so on) also offer search (`q`).
- **Temporary exception** (`docs/tickets/list-1.md`): `GET /api/users` returns the whole filtered list when `page`
  and `size` are both absent. Removed by `docs/tickets/list-2.md` once the front confirms. No other list may do this.

**Personal data**
- Never log it or put it in an error message. `logServerErrorDetail` is off in `bootstrap`, so that a refused
  duplicate does not log the value (the PostgreSQL server log still holds it).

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