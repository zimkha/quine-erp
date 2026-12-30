# T11 : Isolation par store, authentification Keycloak et choix du store

- **Statut :** amendé par le BA (2026-10-28). **Décision Keycloak reconfirmée par le PO le 2026-11-29. Architecte : validé avec modifications (2026-11-29, vérifié contre `main` à `d35785c`) ; voir « Validation Architecte (2026-11-29) », qui prévaut sur toute autre section en cas de désaccord.** Rédigé à l'origine par le BA contre la branche `feature/t7c-registration-creates-owner` (2026-10-28), puis amendé le même jour pour intégrer la décision d'architecture du PO (Keycloak + Spring Security + appartenances en PostgreSQL). Questions PO ouvertes en fin de document ; le ticket avance sur les réponses suggérées. Le numéro T11 est provisoire (T8, T9 et T10 sont déjà réservés). **Avancement : T11-0, T11a, T11c-1, T7c', T11b, T11c-2 développés, avec une première version de T8 (rôles OWNER/MANAGER/STAFF par utilisateur, décision PO du 2026-12-30) et de T9 (admin plateforme : liste et activation seulement ; amorçage T9a option 1). Décisions du 2026-12-30 après relecture : pas de création ni de rattachement d'utilisateur tant que l'organisation n'est pas `ACTIVE` ; le `MANAGER` gère tous les stores du tenant, pas seulement les siens ; un refus Keycloak donne 422 `INVALID_ACCOUNT`. T7c' ajoute un code non prévu pour un refus 400 de Keycloak à la création ; le client `quine-provisioner` porte le scope `kc-admin-api` (Keycloak 26.8.2+).**
- **Workflow :** BA → Architecte → Développeur → Lead Developer (voir `CLAUDE.md`).
- **Sources :** exigence produit du 2026-10-28 ; décision d'architecture du PO du 2026-10-28 (ci-dessous) ; `identity-T7.md` (amendé le même jour : décisions 5, 7, 11 ; T7b remplacé) ; `tenant-scoping-T1-T4.md` ; `endpoints-T5.md` ; `cross-module-conventions-T6.md`.
- **Découpe :** ce ticket regroupe trois sous-tickets livrables séparément (T11a, T11b, T11c). T11b et la partie « réelle » de T11c remplacent le T7b d'origine. Ordre de livraison en section « Découpe et séquencement ».

## Amendement du 2026-10-28 : décision d'architecture du PO

| # | Sujet | Décision |
|---|---|---|
| D1 | Qui fait quoi | **Keycloak gère l'identité** : comptes, mots de passe, émission et signature des jetons. **Spring Security (OAuth2 resource server) valide le jeton et applique les contrôles d'accès.** |
| D2 | Appartenances et permissions | **PostgreSQL (module `identity`) gère les appartenances** utilisateur ↔ tenant ↔ store **et les rôles/permissions métier.** Les rôles ne sont **pas** gérés par Keycloak. |
| D3 | Source de `tenantId` et `storeId` | Ni l'un ni l'autre ne vient d'une claim Keycloak. Ils sont retrouvés **en base** à partir du `sub` du jeton. **Le jeton ne prouve que l'identité.** Conséquence : la révocation d'un rattachement est **immédiate** (pas d'attente de l'expiration du jeton). |
| D4 | Contrôle | Spring décide, pour chaque requête, si l'utilisateur, avec son tenant et son store, a les habilitations pour voir la donnée demandée : isolation **stricte tenant + store**. |

L'exigence produit est **inchangée** : un utilisateur connecté à un store ne voit jamais les données d'un autre store ; il peut être rattaché à plusieurs stores et choisit celui sur lequel il travaille ; chaque store appartient à une organisation ; un tenant à un seul store n'en montre qu'un dans la liste.

**Ce qui est remplacé par rapport à la version précédente de ce ticket :**

- T11b « connexion en deux temps » : `POST /api/auth/login`, jeton d'étape, jeton d'accès maison portant `tenantId` et `storeId`, `NO_STORE_ASSIGNED` à la connexion. **Remplacé** par l'architecture Keycloak (T11b ci-dessous). Nous n'émettons plus aucun jeton.
- T11c : le store n'est plus une claim du jeton. **Adapté** : fournisseurs alimentés par le `SecurityContext` et les appartenances en base.
- La règle « le store ne vient jamais d'un en-tête » est **précisée** : un en-tête peut exprimer une **demande** de store, jamais une autorité. Le store courant n'existe qu'après vérification du rattachement en base (voir « Expression du store actif »).

**Ce qui est conservé :** T11a (avec la clé de liaison vers l'identité Keycloak), la règle d'isolation, l'indiscernabilité 404, les risques de séquencement.

## Validation Architecte (2026-11-29)

**Verdict : T11a, T11c-1, T7c' et T11b + T11c-2 validés avec modifications. Aucun rejet.** Cette section prévaut sur toutes les autres. Les amendements correspondants sont dans `identity-T7.md` (« Amendment of 2026-11-29 ») et `platform-admin-T9.md` (« Amendment of 2026-11-29 »).

Trois changements de structure :
- **Nouvelle tranche T11-0 (retrait du login maison)**, démarrable maintenant, avant T11a.
- **La partie `identity_subject` de T11a passe dans T7c'** : le sujet est créé `NOT NULL` dès le départ, sans phase nullable.
- **Pas de clé étrangère inter-schémas** (A2, option 2) : pas de migration `organization` V4 ; le point 2 de la règle d'isolation et le critère 34 sont amendés.

### Corrections contre le code

1. **Le constat 7 est faux** : T7b-1 est mergé (PR #20) : `POST /api/auth/login`, `NimbusJwtEncoder` HS256, refus au démarrage sans `QUINE_JWT_SECRET`, compose et dossier Postman « 7. Login (T7b-1) ». Il est retiré par T11-0.
2. **Décisions de T7 amendées :** 1 et 11 remplacées ; 6, 7, 10 et 12 amendées ; 5 inchangée (le statut citait « 5, 7, 11 » et la section Impact « 1 et 11 »).
3. **Collisions de numéros de migration :** `organization` V4 est réservé par T9 (round 2, A-3 : V4 à V6) ; `identity` V2 était réservé par T9 A1. Résolution : T11 n'ajoute aucune migration `organization` ; `identity` V2 = T11a, V3 = T7c' ; T9 ne fige plus ses numéros `identity`.
4. **Constat 8 :** il n'y a pas de « plan de migration » du hash dans `identity-T7.md`, et Keycloak ne vérifie pas nativement les hashs BCrypt. Le plan devient : on n'hache plus, on supprime la colonne, on réinitialise les bases locales (T7c'). T7d est absorbé par T7c'.
5. **Critère 24 :** après le retrait du login, `POST /api/auth/login` **sans jeton répond 401** (la chaîne refuse par défaut, chemins non mappés compris) ; avec un jeton valide, 404.
6. **Critère 28** exige un statut `User` qui n'existe pas (Q15 le reporte) : il passe au ticket « gestion des utilisateurs ». T11b couvre seulement « `sub` inconnu → 401 ».
7. **Critère 34 et point 2 de la règle d'isolation** sont intenables sans FK inter-schémas (rejetée). Garantie de remplacement : le store ne vient que d'un fournisseur vérifié ou du port `StoreDirectory`, les signatures de repository exigent `(tenantId, storeId)`, et l'IT cross-store est obligatoire. Risque résiduel accepté, repris par T10 (RLS). Précédent : T9 A-2 (`actor_id` sans FK inter-schémas).
8. `StoreId` est dans `com.zim.organization.domain.valueobject` et utilisé dans 34 fichiers d'`organization` : déplacement mécanique mais non trivial (A1).
9. `STORE_NOT_FOUND` n'existe pas aujourd'hui ; `organization` répond `STORE_DOES_NOT_BELONG_TO_ORGANIZATION` sur ses propres routes. Les deux codes sont distincts, à documenter.
10. `TenantNotResolvedException.MESSAGE` est package-private : à rendre public pour le point d'entrée de T11b. Réutiliser `GenericExceptionAdvice.WWW_AUTHENTICATE_VALUE`.
11. L'id du siège est disponible dans `RegisterOrganizationHandler` avant `ownerRegistrar.register(...)` : A4 faisable sans réordonner.
12. Les questions A1–A10 entrent en collision avec celles de T7 et T9 : les préfixer `T11-A1`, etc. Q4 et Q8 n'existent pas.

### Décisions sur les questions Architecte

| # | Décision |
|---|---|
| **A1** | **`StoreId` passe dans `shared`** (`com.zim.shared.domain.StoreId`, même record avec `generate()` et `from()`, comme `TenantId`), en T11a. La copie d'`organization` est supprimée et ses 34 fichiers ré-importés. Les modules métier le réutilisent. |
| **A2** | **Option 2, pas de FK inter-schémas** (elle rendrait les migrations et les IT d'un module dépendants du schéma `organization`). Port `identity/application/port/StoreDirectory` : `Optional<StoreSnapshot> find(TenantId, StoreId)` et `List<StoreSnapshot> findAll(TenantId, Collection<StoreId>)`, avec `StoreSnapshot(StoreId id, String code, String name, boolean active)`. Adaptateur `OrganizationStoreDirectory` dans `bootstrap`, sur un nouveau handler en lecture d'`organization`, `FindTenantStoresHandler(TenantStoresQuery(tenantId, Set<StoreId>))`, servi par `idx_stores_tenant_id_id` (existant). En base, la table d'appartenance garde seulement la FK composite `(user_id, tenant_id)` vers `identity.users (id, tenant_id)`. Même règle pour les modules métier, CAT compris : un store cible se vérifie par un port d'annuaire, le store courant par `CurrentStoreProvider`. |
| **A3** | **`GET /api/me/stores` vit dans `identity`** : `MeController` → `ListMyStoresHandler` → repository des appartenances puis `StoreDirectory.findAll`. Seulement les stores actifs, triés par `code`. Réponse `{"stores":[{"storeId","storeCode","storeName"}]}`, sans `tenantId`. Endpoint user-scoped : lit `CurrentTenantProvider` et l'id utilisateur du principal, jamais `X-Store-Id`. Un contrôleur dans `bootstrap` est rejeté (perte de l'advice scopé, même argument que T9 A2). |
| **A4** | `OwnerRegistrar.register(OwnerRegistration)`, record `(TenantId tenantId, StoreId headquartersId, String email, String password)` au `toString()` masqué. Appelé après `save` et avant `publish`, comme aujourd'hui. `CreateOwnerHandler` crée l'utilisateur et l'appartenance au siège dans la même transaction, **sans appeler `StoreDirectory`** (le siège vient d'être créé dans la même transaction ; une requête JPQL provoquerait un auto-flush prématuré). |
| **A5** | Les signatures de ports imposent `(TenantId, StoreId)` dès maintenant. La règle ArchUnit (« aucune méthode de repository store sans `StoreId` ») va dans T7b-0b et devient **obligatoire avec le premier module store-scoped** (inventory, sales ou cash), pas avec CAT (tenant-scoped). |
| **A6** | **Dans le filtre, une fois par requête :** `identity/infrastructure/security/SubjectAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken>` appelle un `ResolveSubjectHandler` en lecture et produit un principal `AuthenticatedUser(UserId, TenantId, Set<StoreId>)`, **sans autorités** avant T8. Un `sub` inconnu lève une `AuthenticationException` → point d'entrée → 401 `TENANT_NOT_RESOLVED` (d'où « 401 avant 400 » gratuitement). `IdentityCurrentTenantProvider` et `IdentityCurrentStoreProvider` vivent dans `identity` et lisent `SecurityContextHolder` ; `shared` reste sans framework. Le fournisseur de store (1) lit `X-Store-Id` via `RequestContextHolder` sous forme UUID canonique, (2) vérifie l'appartenance dans le principal, (3) vérifie `StoreDirectory.find(...).active`. Une requête de plus, seulement sur les routes store-scoped. Pas de cache (Q16). |
| **A7** | Pas de colonne de rôle sur l'appartenance. T8 tranche entre rôle par appartenance et table séparée. |
| **A8** | **Dev :** service `keycloak` dans compose, tag exact `quay.io/keycloak/keycloak:26.x` épinglé, `start-dev --import-realm`, realm de dev `docker/keycloak/quine-realm.dev.json`. Secrets en placeholders `${env.X}` résolus à l'import, admin via `KC_BOOTSTRAP_ADMIN_*` avec `${VAR:?}`. **Piège :** l'`iss` vu par le navigateur (`http://localhost:<port>/realms/quine`) diffère de l'URL utilisée par le conteneur. Fixer `KC_HOSTNAME` et donner à l'app **deux** variables : `QUINE_OIDC_ISSUER_URI` (comparée exactement à `iss`) et `QUINE_OIDC_JWK_SET_URI` (URL interne). Décodeur `NimbusJwtDecoder.withJwkSetUri(...)` + `JwtIssuerValidator`, pas de découverte de l'émetteur (le démarrage ne dépend pas de Keycloak). Audience : mapper codé en dur ajoutant `quine-api`, exigée par le validateur. Vérifier que le scope `basic` (qui porte `sub` depuis KC 25) est attaché. **Tests :** `GenericContainer` Testcontainers avec le même realm et un secret aléatoire par run ; pas `dasniko/testcontainers-keycloak` (hors BOM Boot, compatibilité Testcontainers 2 non vérifiée). Keycloak réel seulement dans les IT dédiés ; les autres IT `bootstrap` injectent un faux en mémoire du port de provisionnement. **Clients :** public PKCE `quine-web` ; confidentiel `quine-provisioner` avec compte de service dont le seul rôle est `realm-management/manage-users` (permission d'admin Keycloak, pas un rôle métier : D2 respectée) ; `quine-dev-cli` (direct grant) uniquement dans le realm `.dev`. |
| **A9** | **Accepté, précisé.** (1) `CreateOwnerHandler` vérifie l'e-mail et l'owner unique en base **avant** Keycloak. (2) Nouveau port `identity/application/port/IdentityProviderAccounts` : `IdentitySubject create(Email, PlainPassword)` et `void delete(IdentitySubject)`, contrat « supprimé si l'unité de travail ne commite pas ». (3) Adaptateur Keycloak (`identity/infrastructure/keycloak`, `RestClient` Spring ; pas `keycloak-admin-client`, lourd, RESTEasy et Jackson 2) : crée le compte, lit le `sub` dans l'en-tête `Location` du 201, enregistre une `TransactionSynchronization` dont `afterCompletion` supprime le compte sur `STATUS_ROLLED_BACK` ou `STATUS_UNKNOWN` ; sans synchronisation active, `IllegalStateException`. (4) Compte créé avec `username = email`, activé, mot de passe non temporaire, attribut `quine_managed=true`. (5) **Un 409 Keycloak donne `EMAIL_ALREADY_EXISTS`, sans suppression** (supprimer détruirait le compte d'une inscription concurrente non encore commitée). (6) Keycloak injoignable, timeout, 5xx ou 401 → **503 `IDENTITY_PROVIDER_UNAVAILABLE`**, via une nouvelle exception du kernel `com.zim.shared.error.DependencyUnavailableException(code, message)` mappée **une fois** dans `GenericExceptionAdvice`. (7) Timeouts : connexion 2 s, lecture 5 s (l'appel HTTP tient une connexion base). (8) La politique de mot de passe du realm n'est jamais plus stricte que `PlainPassword` (12 caractères) ; un test le fige. (9) Réconciliation des comptes orphelins : groupe « durcissement avant production ». L'alternative « créer désactivé puis activer » est rejetée. |
| **A10** | `IdentitySubject(String value)`, non vide, au plus 255 caractères, `VARCHAR(255) NOT NULL` avec index unique (OIDC Core §2 : `sub` est une chaîne opaque, pas un UUID). Fixé à la création seulement ; aucun chemin de mise à jour. Jamais d'appariement sur l'e-mail. Pas de synchronisation d'e-mail : dans le realm, l'utilisateur ne peut changer ni e-mail ni username ; un changement d'e-mail sera un cas d'usage de gestion des utilisateurs qui met à jour les deux côtés. L'unicité réelle est `(iss, sub)`, garantie parce que le décodeur n'accepte qu'un émetteur par chaîne. |

### Questions PO (avis Architecte ; le PO confirme)

- **Q1 : oui. Q12 : 401 `TENANT_NOT_RESOLVED`. Q13 : 404. Q5 :** (a) et (c) non ; (d) liste vide, appliqué par `StoreDirectory` à chaque requête. **Q14 :** garder `ownerPassword` pour l'instant ; le contrat `@Size(min=12, max=72)` reste, seule sa justification change. **Q16 :** pas de cache.
- Seule Q14 bloque, et elle bloque T7c'.

### Décisions sur T11c

- **`STORE_NOT_RESOLVED` est supprimé.** Un contrôleur store-scoped appelle `currentTenant()` d'abord : une identité absente est toujours `TENANT_NOT_RESOLVED`. Nouveau paquet `com.zim.shared.store` : `CurrentStoreProvider`, `StoreNotSelectedException` (400 `STORE_NOT_SELECTED`, message fixe, sans écho, aucune ligne dans `validation-message-locale.md`), `StoreNotFoundException` (404 `STORE_NOT_FOUND`). Aucune n'est une `DomainException` (le handler 422 ne peut pas les capter) ; toutes sont mappées dans `GenericExceptionAdvice`, tests de convention mis à jour. **La même `StoreNotFoundException` sert aux handlers qui ciblent un store** (rattachement T11a, CAT-04) : indiscernabilité par construction.
- **Le fournisseur de store smoke lit `X-Store-Id`, pas `X-Smoke-Store`.** Seul le tenant est forgé sous `smoke`. `SmokeStoreProvider` (`bootstrap`) vérifie le store parmi ceux du tenant smoke via le même annuaire : l'en-tête n'est jamais une autorité, et Postman ne change pas à T11b. `FailClosedStoreProvider` hors profil `smoke`.
- Les tests de T11c-1 utilisent un contrôleur store-scoped de test (aucun endpoint store-scoped réel n'existe encore).
- **Critère 37 et « garde conservée » rejetés.** En T11c-2, `SmokeController`, `SmokeTenantProvider`, `SmokeStoreProvider`, `FailClosed*Provider`, `SmokeProfileGuardTest` et `LOCAL_PROFILES` sont supprimés : plus rien n'est forgeable. Le garde-fou pour la fenêtre d'auto-activation est le contrôleur sous `@ConditionalOnProperty(quine.organization.tenant-activation.enabled)`, **désactivé par défaut**.

### Découpe révisée (remplace « Découpe et séquencement »)

| Sous-ticket | Contenu | Dépend de |
|---|---|---|
| **T11-0** | Retrait du login maison (T7b-1), détail ci-dessous | — (démarrable maintenant) |
| **T11a** | `StoreId` partagé ; agrégat `StoreMembership` (`id`, `userId`, `tenantId`, `storeId`, `attachedAt`) ; `StoreMembershipRepository` ; `UserMustNotBeAttachedTwiceRule` (409 `USER_ALREADY_ATTACHED_TO_STORE`, la course sur la contrainte unique donne le même 409) ; `AttachUserToStoreHandler` (utilisateur inconnu dans le tenant → 404 `USER_NOT_FOUND` ; store inconnu, étranger ou inactif → `StoreNotFoundException`) ; `StoreDirectory` + adaptateur `bootstrap` + `FindTenantStoresHandler` ; appartenance de l'owner à l'inscription. Aucun événement de domaine. **`identity` V2 :** `UNIQUE (id, tenant_id)` sur `users` ; table `identity.store_memberships` (PK `id`, `UNIQUE (user_id, store_id)`, FK `(user_id, tenant_id)` → `users` `ON DELETE RESTRICT`, index `(tenant_id, store_id)`). Critères 1–8 ; **9–11 passent à T7c'**. | T11-0 |
| **T11c-1** | `com.zim.shared.store` (ci-dessus), doublures `bootstrap`, mapping 400/401/404, règle d'isolation dans `CLAUDE.md` | T11a (`StoreId` partagé) |
| **T7c'** | Création du compte Keycloak à l'inscription, `identity_subject`, compensation (A9), suppression de BCrypt (détail ci-dessous), Keycloak dans compose, realm de dev, support Testcontainers. Critères 9–11 et 26–27. | T11a, Q14 |
| **T11b + T11c-2** | Une PR en trois commits. Resource server, résolution par `sub`, `GET /api/me/stores`, `X-Store-Id`, fournisseurs réels, suppression des doublures et du profil `smoke`. Toutes les décisions techniques de T7b §9 sont reprises, sauf HS256, le secret, l'audience `quine-tenant` et le validateur `tenantId`. | T11c-1, T7c' |
| **T8** | Rôles et permissions en PostgreSQL | T11b + T11c-2 |

**Ordre : T11-0 → T11a → { T11c-1 ∥ T7c' } → T11b + T11c-2 → T8** (T9b et la suite de T9 après T11b + T11c-2, en parallèle de T8).

### T11-0 : retrait du login maison

**Supprimer (code `identity`) :** `presentation/rest/AuthController`, `presentation/rest/exception/IdentityApiExceptionHandler`, `request/LoginRequest`, `response/LoginResponse` ; `application/command/LoginCommand`, `result/LoginResult`, `handler/LoginHandler`, `exception/InvalidCredentialsException`, `port/AccessTokenIssuer`, `port/PasswordVerifier` ; `domain/valueobject/PasswordAttempt` ; `infrastructure/configuration/TenantJwtConfiguration`, `infrastructure/security/JwtAccessTokenIssuer`, `TenantJwtSettings`, `TenantTokenClaims` ; dans `BcryptPasswordHasher`, l'implémentation de `PasswordVerifier` (`matches` et le garde 72 octets) ; dans `IdentityConfiguration`, les beans `passwordVerifier` et `loginHandler`, `@Import(TenantJwtConfiguration.class)` et le commentaire « one encoder behind both ports ».

**Supprimer (tests) :** `identity` : `LoginHandlerTest`, `PasswordAttemptTest`, `BcryptPasswordVerifierTest`, `JwtAccessTokenIssuerTest`, `TenantJwtConfigurationTest`, `AuthControllerTest`, `presentation/rest/request/RequestDtoConstraintGuardTest` (plus aucun DTO de requête ; à recréer avec le premier). `bootstrap` : `login/LoginIT`, `TestJwtSecret`, `QuineApplicationWithoutSecretIT` (T11b recrée le même schéma en `QuineApplicationWithoutIssuerIT`). Retirer les `registry.add("quine.security.tenant.jwt.secret", …)` de `QuineApplicationIT`, `QuineApplicationWithoutProfileIT` et `RegistrationCreatesOwnerIT`.

**Câblage, configuration, docs :** `QuineApplication` (retirer `AuthController` et `IdentityApiExceptionHandler` de `@Import`) ; `application.yaml` (bloc `quine.security.tenant.jwt.*`) ; `docker-compose.yml` (`QUINE_JWT_SECRET`) ; `README.md` ; `CLAUDE.md` (paragraphes `bootstrap` et `identity`) ; Postman (dossier « 7. Login (T7b-1) », variable `loginFailureMessage`, description).

**Conserver :** A17 (compose `${…:?}`, ports en loopback, `.env` ignoré) ; `Email.parse` et `EmailParseTest` ; les requêtes `lower(e.email) = :email` de `SpringDataUserRepository` et leurs cas dans `UserRepositoryAdapterIT` ; `findByEmail` ; `GenericExceptionAdvice.WWW_AUTHENTICATE_VALUE` ; `IdentityTestApplication` ; les dépendances de `identity/pom.xml` (web, validation, `web-shared` et son test-jar, `spring-security-oauth2-jose` pour le type `Jwt` ; jamais de starter).

**Codes :** `INVALID_CREDENTIALS` est retiré et ne doit pas être réutilisé. `ACCESS_DENIED` (403) passe à T11b, testé unitairement seulement.

### T7c' : BCrypt et `CreateOwnerHandler`

**Supprimer :** `PasswordHash`, `PasswordHasher`, `BcryptPasswordHasher` et son test ; la dépendance `spring-security-crypto` ; `User.passwordHash` et ses champs dans `UserEntity` et `UserPersistenceMapper`. **`identity` V3 :** `DROP COLUMN password_hash` (et `ck_users_password_hash_not_blank`) ; `ADD COLUMN identity_subject VARCHAR(255) NOT NULL` + index unique. Sur une base locale avec des utilisateurs, la migration échoue volontairement ; correctif documenté : `docker compose down -v` (acceptable en une transaction tant qu'aucune base déployée n'existe, `docs/conventions-migrations.md`).

**Conserver et adapter :** `CreateOwnerHandler` (port `IdentityProviderAccounts` au lieu de `PasswordHasher` ; ordre : règles, compte Keycloak, `User.createOwner(id, tenant, email, subject, createdAt)`, appartenance au siège) ; `CreateOwnerCommand` (gagne `headquartersId`, `toString` masqué) ; `PlainPassword` (transmis à Keycloak, jamais stocké) ; `EmailMustBeUniqueRule`, `TenantMustHaveSingleOwnerRule`, `Email`, `OwnerRegistrar` + `OwnerRegistration`, `IdentityOwnerRegistrar` ; le DTO d'inscription et ses textes pinglés.

### Catalogue (`product_catalog.md`)

Le catalogue est tenant-scoped et le `storeId` de chemin est une ressource cible : **CAT n'a pas besoin de T11c-1**, mais du `StoreId` partagé et du patron d'annuaire de T11a. Corrections à faire par le BA : retirer les FK de `catalog` vers `organization.stores` (vérification par un port `StoreDirectory` propre à `catalog` ; AC-05 et AC-15 perdent leur partie SQL sur `store_id`) ; rôles et permissions (`PRODUCT_CREATE`, `TENANT_ADMIN`, AC-10, AC-11, CAT-06) dépendent de **T8**. Ordre : CAT-01 à CAT-03 après validation du brouillon ; CAT-04 et CAT-05 après T11a ; CAT-06 après T8 ; CAT-07 après CAT-06 et T11b.

### Risques ajoutés ou confirmés

- L'appel HTTP à Keycloak dans la transaction d'inscription tient une connexion base (borné par les timeouts).
- Un compte Keycloak orphelin après un crash bloque la réinscription de cet e-mail jusqu'à la réconciliation (chemin 409).
- Deux lectures base par requête store-scoped, une par requête authentifiée.
- Écart entre l'émetteur vu par le navigateur et celui vu par le conteneur.
- `sub` absent si le scope `basic` n'est pas attaché.
- Le fichier de realm de dev (direct grants activés) ne doit jamais être importé hors dev.
- `X-Store-Id` demandera du CORS quand un front navigateur existera (hors périmètre).
- Critère 34 dégradé jusqu'à T10.
- Jusqu'à T8, tout utilisateur rattaché peut appeler tous les endpoints tenant (déjà accepté).

**Porte avant tout environnement accessible de l'extérieur :** T11b + T11c-2, T9c + T9d (+ T9f), T8, et le groupe durcissement (limitation des inscriptions, rôle de migration séparé, TLS/HSTS, réconciliation des orphelins Keycloak, realm de production sans direct grants).

## Exigence produit (2026-10-28)

Les activités de chaque store sont isolées. Un utilisateur connecté à un store ne doit **jamais** voir les données d'un autre store. Cette isolation s'ajoute à l'isolation par tenant (T1-T4).

Un utilisateur peut être rattaché à un ou plusieurs stores. Il choisit, parmi ses stores, celui sur lequel il travaille. Chaque store appartient à une organisation.

## User story

En tant qu'utilisateur d'un tenant, je veux m'authentifier puis travailler sur l'un des stores auxquels je suis rattaché et n'agir que sur les données de ce store, afin que les activités et les données de chaque point de vente restent étanches, même au sein de ma propre organisation.

## Constats (état du code au 2026-10-28)

1. **`User` n'a aucun lien avec un store, ni avec une identité externe.** Il porte `tenantId`, `email`, `passwordHash`, `owner`. `identity.users` n'a que `tenant_id`, et un seul owner par tenant (`uk_users_one_owner_per_tenant`). Il n'y a pas de colonne pour le `sub` d'un jeton.
2. **`CurrentTenantProvider` (`shared`) ne renvoie qu'un `TenantId`.** Il n'existe aucun port « store courant ».
3. **`organization.stores` ne peut pas encore servir de cible à une clé étrangère composite depuis un autre module.**
   - V3 a ajouté `tenant_id` aux stores et la FK composite `(organization_id, tenant_id)` vers `organizations`.
   - `uk_organizations_id_tenant_id` existe sur `organizations`, mais **il n'y a pas de `UNIQUE (id, tenant_id)` sur `stores`**.
   - Un agrégat d'un autre module qui voudrait `FK (store_id, tenant_id) → stores (id, tenant_id)` ne peut pas la déclarer aujourd'hui. Une migration V4 dans `organization` est nécessaire.
4. **`identity` et `organization` ne se référencent pas** (décision 7 de T7 : seul `bootstrap` connaît les deux). `StoreId` vit aujourd'hui dans `organization`. `identity` ne peut donc pas l'importer, et le lien User↔Store pose une question de frontière de modules (question Architecte A1).
5. **Un tenant a une seule organisation** (`uk_organizations_tenant_id`). Pour l'instant : un tenant = une organisation = N stores. Le ticket ne dépend pas de cette contrainte mais la suppose.
6. **Les modules métier (`inventory`, `sales`, `cash`, `customer`...) ne sont pas implémentés.** C'est le bon moment pour fixer la règle d'isolation.
7. **T7a et T7c sont livrés ; T7b (login/JWT maison) n'est pas construit et est remplacé** par le présent ticket. Aujourd'hui, sans profil, tout endpoint tenant-scoped répond 401 (`FailClosedTenantProvider`) ; le profil `smoke` lit `X-Smoke-Tenant`.
8. **Le mot de passe de l'owner est aujourd'hui haché et stocké par `identity`** (BCrypt) et reçu en clair dans l'inscription (`ownerPassword`). Avec Keycloak, c'est Keycloak qui détient le secret. Le plan de migration est dans `identity-T7.md`.

## Expression du store actif (décision de conception à valider)

Le jeton ne porte plus de `storeId`. Il faut donc définir comment le client dit sur quel store il travaille, sans que cela devienne une entrée de confiance.

| Option | Description | Avis du BA |
|---|---|---|
| **A (recommandée)** | **En-tête `X-Store-Id`** sur chaque requête store-scoped. La liste des stores est obtenue par `GET /api/me/stores` (authentifié, tenant résolu, sans store). À **chaque requête**, la plateforme vérifie en base que le couple (utilisateur du `sub`, store demandé) est rattaché et du bon tenant. | Sans état serveur, compatible multi-instances, changement de store gratuit (le client change l'en-tête), révocation immédiate. L'en-tête est une **demande**, jamais une autorité. |
| B | Endpoint de sélection `POST /api/me/active-store` qui mémorise le store actif côté serveur (session ou table). | Introduit un état serveur, un risque d'obsolescence en multi-instances et un second cycle de vie (expiration de la sélection). Non recommandé. |
| C | Claim `storeId` dans le jeton Keycloak (mapper). | **Exclue** par la décision D3 (le jeton ne prouve que l'identité). |

**Règles de l'option A :**

- Le contrôleur d'un endpoint store-scoped appelle `CurrentStoreProvider.currentStore()` une fois par requête ; le fournisseur lit `X-Store-Id` **et le valide contre les appartenances en base**. Une valeur non vérifiée n'atteint jamais une commande.
- En-tête absent ou non UUID sur un endpoint store-scoped : **400 `STORE_NOT_SELECTED`** (recommandation BA ; un 401 ferait croire au client que son jeton est en cause).
- Store demandé **non rattaché à l'utilisateur, inexistant, d'un autre tenant, ou inactif** : **la même réponse**, `STORE_NOT_FOUND`, même statut, même `message`, hors `timestamp`.
- **Arbitrage 403 contre 404 (Architecte et PO).** Recommandation BA : **404**. C'est cohérent avec la convention du projet (la donnée d'un autre tenant ou store est indiscernable d'une donnée absente) et avec le critère du PO (« jamais les données d'un autre store »). Un 403 révélerait l'existence du store. Le 403 reste réservé à T8 (authentifié, store valide, mais permission manquante). Ce 404 s'applique à la **sélection** du store ; sur une ressource d'un autre store (l'en-tête désigne un store rattaché), c'est le 404 habituel de la règle d'isolation.
- Les endpoints **tenant-scoped** (`organization` T5a-e) et `GET /api/me/stores` **ne lisent pas** `X-Store-Id` : un en-tête présent est ignoré.
- Aucun DTO de requête ne porte `storeId` pour désigner le store courant (inchangé).

## Périmètre

### T11a : Rattachement User ↔ Store et liaison à l'identité (module `identity`)

- Un utilisateur peut être rattaché à un ou plusieurs stores **de son propre tenant**.
- **Clé de liaison avec Keycloak :** `User` porte un `identity_subject` (le `sub` Keycloak, UUID), **unique** sur la plateforme, nullable pendant la migration (voir `identity-T7.md`), non modifiable une fois posé. Un `sub` ↔ au plus un `User`. Nom et type exacts (`IdentitySubject`) à l'Architecte.
- Port de lecture « résolution par sujet » : à partir d'un `sub`, retourne l'utilisateur (identifiant, tenant, statut) et ses stores rattachés. C'est la source unique de `tenantId` et de la liste des stores pour T11b/T11c. Il est lu **sans** passer par le jeton.
- Modèle : un lien (utilisateur, store, tenant, date de rattachement). Les identifiants de store sont des UUID typés côté `identity`. Le choix « `StoreId` partagé dans `shared` » ou « type propre à `identity` » est à l'Architecte (A1).
- Cohérence tenant garantie **par la base** : le lien porte `tenant_id` ; FK composite `(user_id, tenant_id)` vers `identity.users` (nécessite un `UNIQUE (id, tenant_id)` sur `users`). La garantie « le store existe et est du même tenant » est traitée en A2.
- Cas d'usage `AttachUserToStoreHandler` (sans endpoint REST dans ce ticket) et règle de domaine d'unicité du lien.
- À l'inscription, **l'owner est rattaché au store siège** créé par l'inscription, dans la même transaction (tout ou rien, décision 4 de T7). Cela fait évoluer le port `OwnerRegistrar` (`organization`, T7c), qui doit transmettre l'identifiant du siège.
- Migration `identity` V2 : colonne `identity_subject` (nullable, index unique partiel), `UNIQUE (id, tenant_id)` sur `users`, table des rattachements.
- Migration `organization` V4 : `UNIQUE (id, tenant_id)` sur `stores` (constat 3).
- T11a **ne dépend pas** de Keycloak : le lien et la colonne existent, ils sont alimentés par T7c' (voir `identity-T7.md`).

### T11b : Authentification Keycloak, resource server et sélection du store

**Remplace le T11b précédent et le T7b d'origine** (les deux sont un seul chantier : voir `identity-T7.md`, T7b').

- **Authentification :** hors de notre API. Le client (front) s'authentifie auprès de Keycloak (code d'autorisation avec PKCE) et présente le jeton signé en `Authorization: Bearer`. Notre application **n'a plus** de `POST /api/auth/login`, ne signe plus de jeton, ne vérifie plus de mot de passe.
- **Validation du jeton :** Spring Security OAuth2 resource server (`spring-boot-starter-oauth2-resource-server`), signature vérifiée par les clés publiques (JWKS) du realm, émetteur (`iss`) et audience contrôlés, expiration contrôlée. L'adresse de l'émetteur vient de la configuration (variable d'environnement, par exemple `QUINE_OIDC_ISSUER_URI`). **L'application refuse de démarrer si elle est absente** (remplace `QUINE_JWT_SECRET`).
- **Résolution de l'identité applicative :** un convertisseur d'authentification lit le `sub` du jeton validé, puis charge en base (port de T11a) l'utilisateur, son tenant et ses stores rattachés. Le résultat est construit **une fois par requête** et placé dans le `SecurityContext`. Les claims `tenantId`, `storeId`, `realm_access`, `resource_access` ou toute autre claim de rôle éventuellement présentes dans le jeton sont **ignorées**.
- **Liste des stores :** `GET /api/me/stores` (authentifié, tenant résolu, sans store) retourne les stores de l'utilisateur (`storeId`, `storeCode`, `storeName`) et **uniquement ceux-là**. Liste vide autorisée (200). Nouvelle catégorie d'endpoint : **user-scoped**. Où vit cet endpoint (le code et le nom viennent de `organization`) : Architecte (A3).
- **Sélection du store :** option A ci-dessus (`X-Store-Id`).
- **Utilisateur inconnu :** un jeton valide dont le `sub` ne correspond à aucun `User` (compte Keycloak sans utilisateur applicatif) ne résout aucun tenant : même réponse que l'absence de jeton (401 `TENANT_NOT_RESOLVED`), pour ne pas révéler quels comptes existent. 401 ou 403 à arbitrer (Q12).
- **Filtre de sécurité :** `SecurityFilterChain` dans `bootstrap` (décision 7 de T7 conservée) : `POST /api/organizations` public, tout le reste authentifié. Le point d'entrée d'authentification écrit le corps `ApiErrorResponse` et l'en-tête `WWW-Authenticate: Bearer realm="quine-erp"`.
- **Rôles et permissions :** non traités ici (T8). Aucune autorité n'est lue dans le jeton. Avant T8, être authentifié et rattaché suffit.
- **Keycloak en développement et en test :** voir « Questions ouvertes » (Q13, A8). Nul secret n'est écrit dans un fichier commité : les secrets viennent de variables d'environnement ou de fichiers locaux non suivis.

### T11c : `CurrentTenantProvider`, `CurrentStoreProvider` et règle d'isolation

Livrée en deux temps.

**T11c-1 (maintenant, avant tout module métier) :**

- Nouveau port `CurrentStoreProvider` dans `shared` (framework-free, `@FunctionalInterface`), jumeau de `CurrentTenantProvider` : `StoreId currentStore()` (type de retour selon A1).
- Exceptions : `StoreNotResolvedException` (401 `STORE_NOT_RESOLVED`, même en-tête `WWW-Authenticate`) pour une absence d'identité authentifiée ; `StoreNotSelectedException` (400 `STORE_NOT_SELECTED`) pour un en-tête absent ou mal formé ; `StoreNotFoundException` (404 `STORE_NOT_FOUND`) pour un store non accessible. Jamais `null`, jamais de valeur par défaut.
- Doublures locales provisoires, dans `bootstrap`, **tant que T11b n'est pas livré** : `FailClosedStoreProvider` (hors profil `smoke`) et `SmokeStoreProvider` (profil `smoke`, lit `X-Smoke-Store`). La garde de déploiement de T7a (refus de démarrer avec `smoke` + profil non local) les couvre.
- Règle d'isolation écrite dans `CLAUDE.md` (Conventions) et gabarit de test cross-store.
- Classification des endpoints : chaque endpoint est **public**, **user-scoped**, **tenant-scoped** ou **store-scoped** (prolonge la règle 2 de T7). Les endpoints `organization` existants (T5a-e) restent **tenant-scoped**.

**T11c-2 (avec T11b) :**

- Implémentations réelles de `CurrentTenantProvider` et `CurrentStoreProvider`, alimentées par **le `SecurityContext` et les appartenances en base** (pas par le jeton) :
  - `currentTenant()` : le tenant de l'utilisateur résolu par le `sub` ; absent → `TenantNotResolvedException` (401 `TENANT_NOT_RESOLVED`).
  - `currentStore()` : la valeur de `X-Store-Id` **uniquement si** elle fait partie des stores rattachés à l'utilisateur ; sinon exceptions ci-dessus.
- **Fail-closed** : aucune valeur par défaut, même quand l'utilisateur n'a qu'un seul store.
- **Retrait des doublures** : `FailClosedTenantProvider`, `SmokeTenantProvider` (comme fournisseur de substitution), `FailClosedStoreProvider`, `SmokeStoreProvider` et leurs tests n'existent plus. Le profil `smoke` ne garde que ce que décide l'Architecte pour `SmokeController` (raccourci d'activation, qui s'appuie alors sur la vraie résolution), et **la garde de déploiement est conservée** pour ce profil (refus de démarrer avec `smoke` + profil non local).

## Hors périmètre

- Endpoints REST de rattachement, de détachement et de gestion des utilisateurs (inviter, lister). Le handler de T11a existe, l'API vient avec le ticket de gestion des utilisateurs ou T8 (Q3).
- Rôles et permissions, y compris par store, et 403 « authentifié mais non autorisé » (T8). Ce ticket pose seulement la **portée** (le store) sur laquelle T8 attachera des rôles, **stockés en PostgreSQL** (décision D2).
- Vue multi-stores, consolidation et reporting transverse aux stores (Q2).
- Tout ce qui relève de la gestion des comptes dans Keycloak (réinitialisation de mot de passe, vérification d'e-mail, MFA, connexion sociale, politique de mots de passe, durée de vie des sessions) : c'est la configuration du realm, pas du code applicatif.
- Rate limiting et verrouillage de compte : portés par Keycloak (détection de force brute) ; la configuration est un sujet d'exploitation.
- Row-level security Postgres (T10). Elle pourra être étendue à `store_id` plus tard.
- Plateforme admin (T9).
- Implémentation de l'isolation dans les modules métier non encore construits : chacun l'applique dans son propre ticket, avec la règle ci-dessous.
- Un utilisateur dans plusieurs tenants (décision 5 de T7, inchangée).
- Modification des `code` d'erreur existants ou de la forme de `ApiErrorResponse`.

## Règle d'isolation (obligatoire pour tout agrégat appartenant à un store)

Un agrégat **appartient à un store** si ses données sont l'activité d'un point de vente (stock, ventes, caisse, mouvements...). Le classement « store » ou « tenant » de chaque agrégat est décidé dans le ticket de son module (Q6). Pour un agrégat store :

1. **Modèle :** il porte un `StoreId` en plus du `TenantId`, tous deux obligatoires et non modifiables après création.
2. **Base :** colonnes `store_id` et `tenant_id` `NOT NULL`, et **clé étrangère composite `(store_id, tenant_id)`** vers `organization.stores (id, tenant_id)` (ou garantie équivalente décidée en A2). Un store ne peut pas être rattaché à un autre tenant, même par une écriture hors domaine.
3. **Origine du store :** le contrôleur appelle `CurrentStoreProvider.currentStore()` **une fois par requête** et le passe dans la commande. Le store courant n'est jamais pris du chemin, de la requête ni du corps ; l'en-tête `X-Store-Id` n'est lu **que par le fournisseur**, qui le valide contre les rattachements en base. Aucun DTO de requête ne déclare de `storeId` pour désigner le store courant, et les réponses ne le renvoient pas en écho (comme pour `tenantId`, T5 décision 11a). Un `storeId` qui désigne une **autre ressource** (par exemple un store de destination d'un transfert) est un cas distinct, à traiter dans le ticket concerné.
4. **Repositories :** toute lecture et toute écriture sont scopées par `(tenantId, storeId)`. Pas de `findById(id)` seul, pas de liste non filtrée. Une requête qui oublie le store ne doit pas compiler : la signature du port impose les deux paramètres.
5. **Étanchéité :** une donnée d'un autre store (même tenant) est **indiscernable d'une donnée absente** : même 404, même `code`, même `message` (hors `timestamp`). Jamais 409 ni 403. Cela vaut aussi pour les cas d'état (« déjà annulé », « déjà clôturé »...) : l'appartenance est testée avant toute règle métier.
6. **Événements de domaine :** ils portent `storeId` (et `tenantId`). Un consommateur ne traite pas un événement hors de son store.
7. **Tests obligatoires par agrégat store :** un test d'intégration cross-store (store A et store B du même tenant, lecture, modification, liste : 404 ou résultat vide, données de A intactes) en plus du test cross-tenant de T1-T4.

## Critères d'acceptation

### T11a : rattachement et liaison à l'identité

1. **Rattachement nominal :** Given un utilisateur U du tenant A et un store S1 du tenant A, when U est rattaché à S1, then le lien existe et U apparaît comme rattaché à S1 dans le port de lecture.
2. **Plusieurs stores :** Given U rattaché à S1, when U est rattaché à S2 (même tenant), then U est rattaché aux deux.
3. **Store d'un autre tenant :** Given U du tenant A et un store S du tenant B, when on tente de rattacher U à S, then le rattachement est refusé et aucun lien n'existe. Un store inexistant et un store d'un autre tenant donnent **la même erreur** (prolonge la règle d'indiscernabilité de T1-T4).
4. **Doublon :** Given U déjà rattaché à S1, when on le rattache à nouveau à S1, then l'erreur est `USER_ALREADY_ATTACHED_TO_STORE` (409, état cible atteint : convention `..._ALREADY_...`) et il n'y a toujours qu'un lien.
5. **Cohérence garantie par la base :** Given une écriture directe en base d'un lien dont le `tenant_id` diffère de celui de l'utilisateur, then la base la rejette (FK composite), même hors domaine.
6. **Owner à l'inscription :** Given une inscription valide, when elle réussit, then l'owner est rattaché au store siège de la nouvelle organisation, dans la même transaction.
7. **Tout ou rien :** Given l'échec du rattachement de l'owner à l'inscription, then l'inscription échoue entièrement : ni organisation, ni tenant, ni utilisateur, ni lien (prolonge la décision 4 de T7).
8. **Store désactivé :** Given un store inactif (T5c), when on y rattache un utilisateur, then le comportement suit la réponse à la Q5. Par défaut : refusé.
9. **Liaison à l'identité :** Given un `sub` S lié à l'utilisateur U, when on cherche par S, then on obtient U, son tenant et ses stores rattachés ; un `sub` inconnu ne donne rien.
10. **Unicité du sujet :** Given un `sub` déjà lié à U, when on tente de le lier à un autre utilisateur, then c'est refusé, y compris par une écriture directe en base (index unique). Un utilisateur n'a qu'un seul `sub`, non modifiable une fois posé.
11. **Migration sans casse :** la migration `identity` V2 s'applique sur une base contenant des utilisateurs existants (sans `sub`) ; ils restent valides et `identity_subject` est `NULL` pour eux.

### T11b : authentification Keycloak, résolution et sélection du store

12. **Requête authentifiée :** Given un jeton Keycloak valide dont le `sub` est lié à l'utilisateur U du tenant A, when U appelle un endpoint tenant-scoped, then la commande porte le tenant A **lu en base**, et la réponse est celle d'avant.
13. **Jeton absent ou invalide :** Given aucun jeton, un jeton expiré, mal signé, d'un autre émetteur ou d'une autre audience, then 401 `TENANT_NOT_RESOLVED` avec `WWW-Authenticate: Bearer realm="quine-erp"`, le corps `ApiErrorResponse` standard, et aucun handler n'est appelé.
14. **Compte sans utilisateur applicatif :** Given un jeton valide dont le `sub` n'est lié à aucun `User`, then la réponse est identique à celle du critère 13 (aucune énumération des comptes).
15. **Claims ignorées :** Given un jeton valide portant une claim `tenantId`, `storeId` ou des rôles (`realm_access`, `resource_access`) qui contredisent la base, then ces claims n'ont aucun effet : le tenant et les stores viennent de la base, et aucune autorité n'est issue du jeton.
16. **Révocation immédiate :** Given U avec un jeton encore valide, when son rattachement à S1 est supprimé, then la requête suivante avec `X-Store-Id: S1` répond 404 `STORE_NOT_FOUND`, sans attendre l'expiration du jeton.
17. **Liste des stores :** Given U rattaché à S1 et S2, when il appelle `GET /api/me/stores`, then il reçoit exactement S1 et S2 (id, code, nom), jamais un store d'un autre tenant ni un store auquel il n'est pas rattaché. Sans rattachement : 200 avec une liste vide.
18. **Store unique :** Given un tenant avec un seul store, then la liste contient ce seul store ; l'en-tête `X-Store-Id` reste exigé sur les endpoints store-scoped (aucune valeur par défaut côté serveur, Q1).
19. **Store valide demandé :** Given U rattaché à S1, when il appelle un endpoint store-scoped avec `X-Store-Id: S1`, then la commande porte S1 et le tenant de U.
20. **En-tête absent ou mal formé :** Given un endpoint store-scoped sans `X-Store-Id`, ou avec une valeur non UUID, then 400 `STORE_NOT_SELECTED` (message pinglé, sans écho de la valeur), et le handler n'est jamais appelé.
21. **Store hors rattachement :** Given U rattaché à S1 mais pas à S2 (même tenant), when il envoie `X-Store-Id: S2`, then 404 `STORE_NOT_FOUND`, même `code`, même `message`, hors `timestamp`.
22. **Store d'un autre tenant, inexistant ou inactif :** réponse strictement identique au critère 21.
23. **Endpoints tenant-scoped et user-scoped :** `X-Store-Id` est ignoré (présent, absent ou invalide) sur les endpoints `organization` T5a-e et sur `GET /api/me/stores`.
24. **Plus de connexion maison :** `POST /api/auth/login` et tout endpoint de sélection émettant un jeton n'existent pas (404). L'application ne stocke, ne journalise ni ne renvoie aucun mot de passe.
25. **Démarrage fail-closed :** hors tests, l'application refuse de démarrer si l'adresse de l'émetteur est absente.
26. **Inscription (avec T7c', voir `identity-T7.md`) :** Given une inscription valide, then l'organisation, le tenant, le compte Keycloak, l'utilisateur applicatif lié par `sub` et le rattachement de l'owner au siège sont créés ; l'owner peut ensuite obtenir un jeton auprès de Keycloak et atteindre ses endpoints.
27. **Inscription atomique malgré Keycloak :** Given une inscription dont la transaction Postgres échoue après la création du compte Keycloak, then le compte Keycloak est supprimé (compensation) ; Given une indisponibilité ou un refus de Keycloak, then l'inscription échoue entièrement. Dans les deux cas, aucune organisation, aucun tenant, aucun utilisateur.
28. **Compte désactivé ou supprimé :** comportement selon la réponse à la Q15. Par défaut : un utilisateur désactivé ne résout plus de tenant (401 immédiat), indépendamment de la validité de son jeton.

### T11c : fournisseurs et isolation

29. **Fail-closed :** Given aucune identité authentifiée dans le contexte, when un endpoint tenant-scoped ou store-scoped appelle son fournisseur, then 401 (`TENANT_NOT_RESOLVED` ou `STORE_NOT_RESOLVED`) avec `WWW-Authenticate`, le corps standard, et le handler n'est jamais appelé.
30. **Ordre des étapes :** jeton (401, par la chaîne de filtres, avant tout le reste) ; validation de format (400) ; tenant (401 `TENANT_NOT_RESOLVED`) ; store (400 `STORE_NOT_SELECTED`, puis 404 `STORE_NOT_FOUND`) ; puis dans le handler : appartenance (404), value objects (422), règles métier (409). Sur les endpoints non publics, le 401 précède le 400 (décision 9 de T7).
31. **Entrée appelant ignorée :** Given un corps ou une requête portant un autre `storeId` ou `tenantId`, then la commande porte les valeurs du fournisseur.
32. **Autre store, même tenant :** Given une donnée de S1 et U travaillant sur S2, when U la lit, la modifie ou la liste, then c'est 404 (ou liste vide), identique à une donnée absente. Jamais 409, jamais 403. La donnée de S1 est intacte.
33. **Autre tenant :** le critère 32 vaut aussi pour un store d'un autre tenant (non-régression T1-T4).
34. **Écriture hors cohérence :** Given une écriture directe d'un agrégat avec un `store_id` d'un autre tenant, then la base la rejette (FK composite).
35. **Endpoints tenant-scoped existants :** les endpoints `organization` T5a-e se comportent comme avant (le store n'est pas lu).
36. **Doublures retirées (avec T11c-2) :** `FailClosedTenantProvider`, `SmokeTenantProvider` (fournisseur de substitution), `FailClosedStoreProvider` et `SmokeStoreProvider` n'existent plus. L'application démarre et la collection Postman tourne avec de vrais jetons Keycloak.
37. **Garde de déploiement conservée :** avec le profil `smoke` et un profil non local, l'application refuse de démarrer.

## Règles métier

- Un utilisateur n'agit jamais sans tenant **ni** sans store résolus pour les données d'un store.
- **Le jeton prouve l'identité, rien d'autre.** Le tenant, les stores accessibles et les permissions sont établis par la plateforme **à partir de la base**, retrouvés par le `sub` du jeton validé. Aucune claim du jeton ne détermine un tenant, un store ou un droit.
- Le store courant est une **demande** de l'appelant (`X-Store-Id`), acceptée **uniquement** si l'utilisateur y est rattaché. Elle est vérifiée à **chaque requête**.
- Un utilisateur n'est rattaché qu'à des stores de son propre tenant.
- Pour tout store non accessible (inexistant, d'un autre tenant, non rattaché, inactif), la réponse est la même : le refus ne révèle pas l'existence du store.
- Un `sub` correspond à au plus un utilisateur applicatif ; un utilisateur a au plus un `sub`, non modifiable.
- Un lien utilisateur-store est unique par couple (utilisateur, store).
- L'owner est rattaché au store siège à l'inscription.
- Retirer un rattachement (ou désactiver l'utilisateur) prend effet à la requête suivante.
- Les rôles et permissions sont ceux de PostgreSQL ; ceux d'un jeton Keycloak ne sont jamais utilisés pour décider d'un accès.
- Tout agrégat appartenant à un store respecte la « Règle d'isolation » ci-dessus.
- Une donnée d'un autre store est indiscernable d'une donnée absente (404, jamais 409 ni 403).
- L'inscription est tout ou rien, y compris vis-à-vis du compte Keycloak (compensation).

## Découpe et séquencement

| Sous-ticket | Contenu | Dépend de | Livrable quand |
|---|---|---|---|
| **T11a** | Rattachement User↔Store, `identity_subject`, port de résolution par sujet, migrations (`organization` V4 ; `identity` V2), handler, rattachement de l'owner à l'inscription | T7a, T7c (faits) | **Maintenant.** Indépendant de Keycloak. |
| **T11c-1** | `CurrentStoreProvider` (`shared`), exceptions, doublures provisoires `bootstrap`, mapping 400/401/404, règle d'isolation dans `CLAUDE.md` | T11a (type `StoreId`, A1) | **Maintenant, avant tout module métier.** |
| **T7c'** (voir `identity-T7.md`) | L'inscription crée le compte Keycloak, lie le `sub`, compensation ; migration du mot de passe haché | T11a, A8 (Keycloak local) | Avant T11b. |
| **T11b = T7b'** | Resource server, résolution par `sub`, `GET /api/me/stores`, `X-Store-Id` | T11a, T11c-1, T7c' | **Avant tout déploiement réel.** Remplace T7b. |
| **T11c-2** | Fournisseurs réels, retrait des doublures, garde conservée | T11b | Avec T11b (même PR ou juste après, jamais T11b sans T11c-2). |
| **T7d** (voir `identity-T7.md`) | Nettoyage final du hachage maison (V3 `identity`) | T7b' en production locale validée | Après T11b. |
| **T8** | Rôles et permissions en PostgreSQL, appliqués par Spring Security | T11b | Après. |

**Ordre de livraison : T11a → T11c-1 → T7c' → T11b + T11c-2 → T7d → T8.**

Règles pendant que T11b reste à faire :
1. Un module obtient son store uniquement de `CurrentStoreProvider`, jamais d'un en-tête, du chemin, d'une requête ou du corps, lus directement. Aucun module ne lit `X-Smoke-Store` ni `X-Store-Id` lui-même.
2. Tout nouvel agrégat est classé **store** ou **tenant** dans son ticket, et tout nouvel endpoint **public**, **user-scoped**, **tenant-scoped** ou **store-scoped**.
3. Jusqu'à T11b, seuls les runs locaux sont possibles (profil `smoke`). T11b reste la porte avant tout déploiement réel.

## Impact sur les autres tickets et documents

**`identity-T7.md` : amendé le même jour.** T7b (login, JWT HS256, `QUINE_JWT_SECRET`, `FailClosedTenantProvider`) remplacé par T7b' ; décision 1 et 11 remplacées ; plan de migration des éléments livrés en T7a/T7c ; T8 précisé.

**T8 (rôles et permissions) : à cadrer par le PO (Q3)**
- Les rôles et permissions sont en PostgreSQL (module `identity`) et appliqués par Spring Security (autorités construites à partir de la base, au même moment que les appartenances). Aucun rôle Keycloak.
- T8 doit décider si un rôle est porté par l'utilisateur (global au tenant) ou par le rattachement (rôle par store). T11a prépare le second choix (le lien existe) sans le trancher (A7).
- 403 reste réservé à T8.

**`CLAUDE.md`**
- Section Multi-tenancy : ajouter l'isolation par store (second niveau d'isolation) et la règle d'isolation.
- Section Conventions / Tenant : `CurrentStoreProvider`, exceptions de store, classification des endpoints (public / user-scoped / tenant-scoped / store-scoped), ordre des étapes, même 404 pour un autre store, « le jeton ne prouve que l'identité ».
- Description de `identity` : rattachement User↔Store, `identity_subject`, résolution par sujet ; Keycloak gère l'identité, PostgreSQL les appartenances et les permissions.
- Description de `bootstrap` : resource server, `SecurityFilterChain`, `OwnerRegistrar` enrichi, retrait des doublures après T11b.
- Section Commands : démarrer Keycloak (`docker compose`), variables d'environnement requises.

**Collection Postman (`docs/postman/quine-erp-organization.postman_collection.json` et l'environnement local)**
- Jusqu'à T11b : `X-Smoke-Store` aux requêtes store-scoped (il n'y en a pas encore ; seulement quand un module en aura), description mise à jour.
- Après T11b : le dossier de préparation devient « Register, Get token (Keycloak), List stores » ; `{{tokenA}}` et `{{tokenB}}` sont des jetons obtenus auprès de Keycloak (client de développement dédié, jamais en production) ; `{{storeA1}}` est envoyé en `X-Store-Id`. Aucun identifiant ni secret dans la collection exportée : variables d'environnement Postman locales non commitées.
- Nouveaux scénarios : liste des stores, appel avec store rattaché (200), store hors rattachement (404 identique au store inexistant), en-tête absent (400), rattachement retiré (404 immédiat), claim `tenantId` falsifiée ignorée, cross-store (404).
- L'inscription garde ses champs (`ownerEmail`, `ownerPassword`) tant que la Q14 n'est pas tranchée.

**Autres**
- `docker-compose.yml` : service Keycloak (import du realm), variables d'environnement de l'émetteur et du client d'administration (références uniquement, pas de valeur commitée).
- `validation-message-locale.md` : une ligne si `STORE_NOT_SELECTED` introduit un texte pinglé pour l'en-tête ; sinon aucune.
- `docs/conventions-migrations.md` : les migrations `organization` V4 et `identity` V2/V3 sont acceptables en une transaction tant qu'aucune base déployée n'existe (même caveat que V3).
- `README.md` : si le flux de connexion y est décrit.

## Risques acceptés

- Un jeton volé reste valable jusqu'à son expiration **comme preuve d'identité** (durée de vie courte à fixer côté realm). En revanche, il ne donne accès qu'à ce que la base autorise à cet instant : une révocation de rattachement est immédiate.
- **Disponibilité :** l'authentification dépend de Keycloak (émission des jetons) et la validation des jetons de ses clés publiques (mises en cache par Spring). Une panne de Keycloak bloque les nouvelles connexions et les inscriptions ; elle ne bloque pas les jetons déjà émis et encore valides.
- **Coût par requête :** un accès base par requête pour résoudre tenant et stores (Q16 : cache), contre une révocation immédiate demandée par le PO.
- **Non-transactionnalité Keycloak/Postgres :** un compte Keycloak orphelin est possible en cas de crash entre les deux (inoffensif : sans `User`, il ne résout aucun tenant), d'où une réconciliation (A9).
- Tant que T8 n'existe pas, tout utilisateur rattaché peut appeler les endpoints tenant-scoped (ajouter un store, clôturer l'organisation...). Le rattachement à un store n'est pas une permission.

## Définition of Done

**T11a**
- Tests unitaires (sans Spring) : agrégat/lien, règle d'unicité, handler de rattachement, rejet d'un store d'un autre tenant, handler d'inscription qui échoue si le rattachement échoue (aucune organisation sauvegardée), `identity_subject` (unicité, immuabilité), résolution par sujet.
- `*IT` Testcontainers : contrainte composite (critère 5), unicité du lien, unicité du `sub` (critère 10), migrations `organization` V4 et `identity` V2 appliquées sur une base avec données existantes.
- `*IT` dans `bootstrap` : l'inscription crée l'organisation, l'owner et son lien au siège ; un échec de lien annule tout.
- `OwnerRegistrar` et son adaptateur mis à jour ; `CLAUDE.md` à jour pour la partie `identity`.

**T11c-1**
- Tests unitaires : `CurrentStoreProvider` fail-closed, exceptions, doublures.
- `@WebMvcTest` : mapping 400/401/404, ordre des étapes, store capturé dans la commande par `ArgumentCaptor`, `verifyNoInteractions(handler)` pour les cas 400 et 401.
- Test de démarrage : refus avec `smoke` + profil non local.
- `CLAUDE.md` : règle d'isolation et conventions écrites. Un gabarit de test cross-store est fourni.
- Les tests existants de `organization` restent verts.

**T11b + T11c-2**
- Tests unitaires : convertisseur d'authentification (sub → utilisateur → autorités vides avant T8), fournisseurs réels, claims ignorées, utilisateur inconnu.
- `@WebMvcTest` avec jetons simulés (`jwt()` de `spring-security-test`) : critères 12 à 25 et 29 à 31, dont l'identité stricte des réponses 404 (hors rattachement, autre tenant, inexistant, inactif).
- `*IT` avec **Keycloak réel en Testcontainers** (realm importé) : inscription, obtention d'un jeton, appel d'un endpoint, liste des stores, retrait d'un rattachement puis 404 immédiat, puis cross-store et cross-tenant ; échec de transaction après création du compte Keycloak suivi de la suppression du compte (critère 27).
- Démarrage : refus sans adresse d'émetteur ; refus de `smoke` + profil non local.
- Doublures retirées ; collection Postman exécutée de bout en bout avec de vrais jetons.

## Dépendances

- T1-T5f, T6, T7a, T7c : mergés.
- T7b d'origine : **remplacé** par T11b/T7b' (voir `identity-T7.md`).
- T8, T9, T10 : dépendent de T11b et sont influencés par T11 (voir ci-dessus).

## Questions ouvertes

**Architecte**
- **A1 : où vit `StoreId` ?** `identity` ne peut pas importer `organization` (décision 7 de T7). Proposition BA : un `StoreId` dans `shared` (kernel partagé, comme `TenantId`), réutilisé par `organization`, `identity` et les modules métier.
- **A2 : comment garantir en base qu'un store rattaché existe, est du même tenant, et est actif ?** Option 1 : FK composite inter-schémas `identity.user_stores (store_id, tenant_id) → organization.stores (id, tenant_id)`, la garantie la plus forte mais elle couple deux schémas, ce que `CLAUDE.md` évite. Option 2 : port `StoreDirectory` côté `identity` avec adaptateur dans `bootstrap` (comme `OwnerRegistrar`), qui vérifie à l'écriture et à la lecture (statut du store) sans garantie en base. Le même choix vaut pour les modules métier (règle d'isolation, point 2).
- **A3 : où vit `GET /api/me/stores` ?** Les code et nom des stores viennent d'`organization`. Soit un contrôleur dans `bootstrap` qui compose les deux modules, soit `identity` renvoie des identifiants que `bootstrap` enrichit.
- **A4 : forme du port `OwnerRegistrar`** enrichi de l'identifiant du siège, et ordre des opérations (le siège est créé avant le rattachement). Voir aussi A9 pour l'appel à Keycloak.
- **A5 : garantie technique « un repository store sans store ne compile pas ».** Signature des ports, ou ArchUnit (reporté jusqu'au second module). Le premier module métier de type store est le déclencheur naturel.
- **A6 : résolution des appartenances une fois par requête**, où (convertisseur d'authentification, filtre, composant à portée requête) et comment les exposer aux fournisseurs de `shared` sans que `shared` dépende de Spring.
- **A7 :** un rattachement doit-il porter dès maintenant une colonne de rôle (préparation de T8), ou la laisser à T8 ?
- **A8 : Keycloak en développement et en test.**
  - Test : Testcontainers (module Keycloak ou conteneur générique avec import du realm) pour les `*IT` ; `spring-security-test` pour les `@WebMvcTest`. Docker déjà requis par les `*IT`.
  - Développement : service dans `docker-compose.yml`, avec import du realm. Aucun secret commité : administrateur et secret du client d'administration en variables d'environnement.
  - Realm et clients à définir : realm `quine` ; client public à code d'autorisation + PKCE pour le front ; client confidentiel à compte de service, limité à la gestion des utilisateurs, pour le provisionnement ; accès direct par mot de passe seulement dans le realm de dev/test, pour Postman et les `*IT`, jamais en production ; audience contrôlée ; durée de vie courte du jeton d'accès.
- **A9 : création du compte Keycloak à l'inscription et atomicité.** Keycloak n'est pas transactionnel avec Postgres. Recommandation BA : l'adaptateur de `OwnerRegistrar` crée le compte Keycloak (après avoir vérifié en base que l'e-mail est libre, pour éviter un compte orphelin évitable), lie le `sub` à l'utilisateur dans la même transaction Postgres, et enregistre une **compensation à la fin de la transaction en cas d'annulation** (suppression du compte Keycloak). Résiduel : crash entre les deux, donc un compte orphelin, résorbé par une réconciliation périodique (comptes Keycloak créés par l'application sans `User`). Alternative : créer le compte désactivé puis l'activer après commit (plus sûr, mais un owner peut se retrouver non activé si l'activation échoue). Statut HTTP et `code` de l'échec « Keycloak indisponible » à l'Architecte (502/503), sans changer les codes existants.
- **A10 : mapping `sub` ↔ `User`.** Un `sub` Keycloak est un UUID : type `IdentitySubject` ou `UUID`, nullable puis NOT NULL (voir `identity-T7.md`). La liaison ne se fait jamais sur l'e-mail (un e-mail peut changer côté Keycloak) ; l'e-mail applicatif reste la valeur stockée à l'inscription. Que devient l'e-mail si le compte Keycloak change d'adresse (synchronisation, ou aucune) ?

**Product owner**

- **Q1 : store unique.** Si le tenant n'a qu'un store, le client doit-il quand même l'envoyer ? *Suggestion BA : oui, comportement uniforme et fail-closed ; le client enchaîne sans écran quand la liste n'a qu'un élément.*
- **Q2 : owner et vue multi-stores.** L'owner est-il rattaché uniquement au siège à l'inscription ? Peut-il voir ou consolider les données de tous les stores ? Cela contredit « jamais les données d'un autre store » si l'owner voit tout. *Suggestion BA : l'owner est rattaché au siège ; toute vue transverse est un ticket de reporting séparé, avec ses règles et son accès explicite.*
- **Q3 : qui rattache les utilisateurs aux stores ?** L'owner, un administrateur de store, T8 ? Un rôle est-il porté par l'utilisateur ou par le rattachement ? *Suggestion BA : ticket « gestion des utilisateurs » séparé, rôle par rattachement.*
- **Q5 : store désactivé (T5c).** (a) Peut-on encore y travailler ? (c) Peut-on y rattacher un nouvel utilisateur ? (d) Un utilisateur dont tous les stores sont inactifs ? *Suggestion BA : non à (a) et (c), puisque la vérification est faite à chaque requête (effet immédiat) ; (d) revient à « sans store » (liste vide).* La partie « jusqu'à l'expiration du jeton » de la version précédente est caduque.
- **Q6 : quelles données sont par store et lesquelles par tenant ?** Catalogue produits, clients, fournisseurs : partagés entre les stores d'un tenant, ou propres à chaque store ? *Suggestion BA : catalogue, clients et fournisseurs par tenant ; stock, ventes et caisse par store. À confirmer module par module, avant le premier ticket métier.*
- **Q7 : visibilité du code et du nom des stores.** Acceptable que l'utilisateur voie le code et le nom de ses propres stores ? *Suggestion BA : oui, et jamais ceux des autres.*
- **Q9 : organisation suspendue ou close.** Un utilisateur peut-il travailler sur un store dont l'organisation est `SUSPENDED` ou `CLOSED` ? *Suggestion BA : à poser avec le ticket du cycle de suspension ; non traitée ici.*
- **Q10 : détachement et dernier store.** Peut-on détacher un utilisateur de son dernier store ? Le siège peut-il être détaché de l'owner ? *Suggestion BA : l'owner ne peut jamais être détaché de tous ses stores ; à traiter avec la gestion des utilisateurs.*
- **Q11 :** le changement de siège (T5b) modifie-t-il le rattachement de l'owner ? *Suggestion BA : non, le rattachement est indépendant du statut de siège.*
- **Q12 : compte authentifié sans utilisateur applicatif.** 401 `TENANT_NOT_RESOLVED` (cohérent avec la décision « 403 réservé à T8 » et sans énumération) ou 403 (plus parlant pour le client) ? *Suggestion BA : 401, par cohérence avec la décision déjà prise.*
- **Q13 : arbitrage 403 contre 404** pour un store demandé mais non rattaché (voir « Expression du store actif »). *Suggestion BA : 404.*
- **Q14 : mot de passe à l'inscription.** Le champ `ownerPassword` reste-t-il dans l'inscription (transmis à Keycloak, jamais stocké par nous), ou l'owner définit-il son mot de passe auprès de Keycloak (lien reçu par e-mail, action requise) ? *Suggestion BA : conserver `ownerPassword` à court terme pour ne pas casser le contrat ; passer au flux Keycloak dans un ticket dédié si le PO veut qu'aucun mot de passe ne transite par notre API.*
- **Q15 : suppression ou désactivation d'un compte.** Qui peut désactiver un utilisateur, et que devient-il ? *Suggestion BA : la désactivation doit (1) désactiver le compte Keycloak (plus de nouveau jeton) et (2) rendre l'utilisateur inactif en base, pour que la résolution échoue immédiatement avec un jeton encore valide. La suppression conserve l'historique métier (les données créées restent attribuées). Dans les deux cas, ticket « gestion des utilisateurs ». Impose un statut sur `User` (à introduire avec ce ticket, pas avant).*
- **Q16 : cache des appartenances.** Une résolution par requête (aucun cache) donne la révocation immédiate demandée. *Suggestion BA : pas de cache au départ ; si la charge l'exige, cache à durée très courte avec invalidation sur chaque écriture d'appartenance, et accepter par écrit la fenêtre de latence (multi-instances).*
