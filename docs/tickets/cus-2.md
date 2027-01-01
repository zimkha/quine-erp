# CUS-2 : Modifier, désactiver et réactiver un client

- **Statut :** rédigé par le BA, Q1 et Q2 sont tranchées (voir « Décisions du product owner »). Validé par l'Architecte.
- **Workflow :** BA → Architecte → Développeur → Lead Developer.
- **Sources :** `customer-supplier-overview.md`, `cus-1.md`, `catalog-C2.md`, `CLAUDE.md`, code de `customer/` et `catalog/`.

## Titre

Faire vivre les fiches clients d'un tenant

## Contexte / Pourquoi

CUS-1 permet de créer et de consulter un client, mais pas de le corriger. Un numéro erroné reste définitif et bloque ce numéro pour le bon client. Un client perdu de vue reste mélangé aux autres. CUS-2 permet de corriger une fiche, de la retirer sans la supprimer et de la remettre en service.

## Acteur(s)

- `OWNER` et `MANAGER` : modifient, désactivent, réactivent.
- `STAFF` : aucun accès.
- Plateforme : aucun accès.

## User stories

- En tant qu'`OWNER` ou `MANAGER`, je veux corriger la fiche d'un client, afin que ses coordonnées restent justes.
- En tant qu'`OWNER` ou `MANAGER`, je veux changer ou retirer un numéro de téléphone, afin que l'ancien numéro puisse servir à un autre client.
- En tant qu'`OWNER` ou `MANAGER`, je veux désactiver un client, afin de le distinguer des clients en service sans perdre sa fiche.
- En tant qu'`OWNER` ou `MANAGER`, je veux réactiver un client, afin de le reprendre sans le recréer.

## Critères d'acceptation

### Modification

1. **Nominal.** Given un client du tenant, when un `OWNER` ou un `MANAGER` envoie la fiche corrigée avec la version lue, then 200 avec les nouvelles valeurs normalisées et une version incrémentée. `customerId`, `code`, `status` et `createdAt` sont inchangés.
2. **Manager.** Given un `MANAGER`, rattaché ou non à une boutique, then même résultat. `X-Store-Id` est sans effet.
3. **Champs immuables et ignorés.** Given un corps contenant `code`, `status`, `tenantId`, `customerId`, `createdAt` ou `createdBy`, then ces valeurs n'ont aucun effet.
4. **Effacer un champ facultatif.** Given un client avec téléphone, e-mail, adresse, ville, identifiant fiscal ou note, when la modification envoie ce champ absent, `null` ou blanc, then il est effacé (`null` dans la réponse).
5. **Nom.** Given un nom absent ou blanc, then 400 `VALIDATION_FAILED`. Given un nom fait seulement d'espaces insécables, then 422 `INVALID_CUSTOMER_NAME`.
6. **Type.** Given un autre type valide, then il est enregistré. Given `type` absent ou `null`, then 400 `VALIDATION_FAILED`. Given une valeur vide ou hors liste, then 422 `INVALID_CUSTOMER_TYPE`. Contrairement à la création, aucun type par défaut n'est appliqué : une entreprise ne doit pas devenir un particulier par oubli.
7. **Longueur.** Given un champ dépassant sa longueur, then 400 `VALIDATION_FAILED`.
8. **Valeurs refusées.** Given une valeur au format interdit, then 422 avec le code du champ, comme à la création.
9. **Tout ou rien.** Given une modification refusée, quel qu'en soit le motif, then aucun champ ne change et la version reste la même.
10. **Aucun changement.** Given des valeurs identiques à celles enregistrées après normalisation (par exemple le même numéro écrit autrement, ou le même e-mail en majuscules), then 409 `CUSTOMER_ALREADY_UP_TO_DATE`. Un changement de casse ou d'accents dans le nom ou la ville est un changement.
11. **Client inactif.** Given un client `INACTIVE`, when on le modifie, then la modification est acceptée et il reste `INACTIVE`.
12. **Noms et e-mails identiques.** Given un autre client avec le même nom, e-mail ou identifiant fiscal, then la modification est acceptée.
13. **Recherche à jour.** Given un nom, un téléphone ou une ville modifiés, then la recherche, le filtre ville et le tri utilisent les nouvelles valeurs, et les anciennes ne trouvent plus ce client.

### Téléphone

14. **Changement.** Given un numéro libre, then il est enregistré sous sa forme normalisée (règles de CUS-1). Given un numéro sans indicatif ou mal formé, then 422 `INVALID_PHONE`.
15. **Numéro déjà pris.** Given le numéro appartient à un autre client du tenant, actif ou inactif, then 409 `CUSTOMER_PHONE_ALREADY_EXISTS`.
16. **Numéro conservé.** Given le client garde son numéro et change un autre champ, then aucun conflit de téléphone.
17. **Numéro libéré.** Given un numéro changé ou effacé, then l'ancien peut être attribué à un autre client, par création ou modification.
18. **Concurrence entre fiches.** Given deux clients différents reçoivent en même temps le même numéro libre, then une seule modification réussit, l'autre reçoit 409 `CUSTOMER_PHONE_ALREADY_EXISTS`.
19. **Concurrence avec une création.** Given une modification et une création visent en même temps le même numéro, then une seule réussit, l'autre reçoit 409 `CUSTOMER_PHONE_ALREADY_EXISTS`.
20. **Autre tenant.** Given le numéro existe chez un autre tenant, then la modification réussit et rien ne révèle l'autre fiche.

### Version

21. **Version périmée.** Given deux personnes ont lu la même fiche et la première l'a modifiée, when la seconde enregistre, then 409 `CONCURRENT_MODIFICATION` et les valeurs de la première sont conservées.
22. **Renvoi de la même demande.** Given une modification réussie, when elle est renvoyée avec l'ancienne version, then 409 `CONCURRENT_MODIFICATION` (et non `CUSTOMER_ALREADY_UP_TO_DATE`).
23. **Après un changement de statut.** Given une fiche lue puis désactivée ou réactivée, when on enregistre avec la version lue avant, then 409 `CONCURRENT_MODIFICATION`.
24. **Version absente.** Given `version` absente ou `null`, then 400 `VALIDATION_FAILED`. Given une version jamais émise, then 409 `CONCURRENT_MODIFICATION`.
25. **Modifications simultanées.** Given deux enregistrements réellement simultanés avec la même version, then un seul réussit, l'autre reçoit `CONCURRENT_MODIFICATION`.

### Désactivation et réactivation

26. **Désactivation.** Given un client `ACTIVE`, then 200 avec la fiche `INACTIVE`, version incrémentée. Aucune version n'est demandée.
27. **Effets.** Given un client désactivé, then il reste consultable, modifiable et présent dans la liste sans filtre ; `status=INACTIVE` le retrouve et `status=ACTIVE` l'exclut.
28. **Code et téléphone réservés.** Given un client inactif, when on crée un client, ou qu'on en modifie un, avec son numéro, then 409 `CUSTOMER_PHONE_ALREADY_EXISTS`. Given une création avec son code saisi, then 409 `CUSTOMER_CODE_ALREADY_EXISTS`.
29. **Désactivation répétée.** Given un client `INACTIVE`, then 409 `CUSTOMER_ALREADY_INACTIVE`, sans changement de version.
30. **Réactivation.** Given un client `INACTIVE`, then 200 avec la fiche `ACTIVE`, mêmes informations, version incrémentée.
31. **Réactivation répétée.** Given un client `ACTIVE`, then 409 `CUSTOMER_ALREADY_ACTIVE`.
32. **Actions simultanées.** Given deux désactivations (ou réactivations) réellement simultanées, then une réussit, l'autre reçoit `CONCURRENT_MODIFICATION` ; un nouvel essai donne `CUSTOMER_ALREADY_*`.

### Isolation, rôles et état

33. **Isolation.** Given un client de B, when A le modifie, le désactive ou le réactive, then 404 `CUSTOMER_NOT_FOUND`, identique (hors `timestamp`) à un identifiant inconnu, quelles que soient la version et les valeurs envoyées (à format de requête valide). Rien ne change chez B.
34. **Non authentifié ou jeton plateforme.** Then 401 `TENANT_NOT_RESOLVED`.
35. **`STAFF`.** Then 403 `ACCESS_DENIED` sur les trois endpoints.
36. **Organisation non `ACTIVE`.** Given un client du tenant et une demande valide, then 409 `ORGANIZATION_<STATE>` (en attente, suspendue, rejetée, close) et rien n'est écrit.

### Trace

37. **Dernier changement.** Given une modification, une désactivation ou une réactivation réussie, then l'auteur et la date de ce dernier changement sont enregistrés. Ils ne sont pas renvoyés. Un refus ne les change pas, et le créateur et la date de création restent intacts.

## Règles métier

- Le code, le tenant, la date de création et le créateur ne changent jamais.
- La modification remplace toutes les données modifiables : un champ facultatif non envoyé est effacé.
- Les règles de valeur et de normalisation sont celles de CUS-1.
- Le téléphone, quand il est renseigné, reste unique par tenant, inactifs compris. Le changer ou l'effacer libère l'ancien ; désactiver ne le libère pas.
- Un client est `ACTIVE` ou `INACTIVE`. Seules la désactivation et la réactivation changent ce statut.
- Aucune action n'est sans effet silencieux.
- La modification exige la version lue. Les changements de statut n'en demandent pas, mais l'incrémentent.
- Aucun client n'est supprimé physiquement.
- Les clients ne sont accessibles que pour une organisation `ACTIVE`.
- Les données personnelles ne sont ni journalisées par l'application, ni reprises dans un message d'erreur ou un événement.
- La modification, la désactivation et la réactivation sont des faits métier (`CustomerDetailsUpdated`, `CustomerDeactivated`, `CustomerReactivated` : tenant, client, code, type), sans donnée personnelle.

## Données

| Donnée | Dans la modification | Absent, `null` ou blanc | Maximum | Code 422 |
|---|---|---|---|---|
| `name` | Obligatoire | 400 | 200 | `INVALID_CUSTOMER_NAME` |
| `type` | Obligatoire | 400 si absent ou `null` ; 422 si vide | - | `INVALID_CUSTOMER_TYPE` |
| `version` | Obligatoire | 400 | - | - |
| `phone` | Facultatif | Effacé | 30 | `INVALID_PHONE` |
| `email` | Facultatif | Effacé | 254 | `INVALID_EMAIL` |
| `address` | Facultatif | Effacé | 250 | `INVALID_ADDRESS` |
| `city` | Facultatif | Effacé | 100 | `INVALID_CITY` |
| `taxIdentifier` | Facultatif | Effacé | 50 | `INVALID_TAX_IDENTIFIER` |
| `note` | Facultatif | Effacé | 1000 | `INVALID_CUSTOMER_NOTE` |
| `code`, `status`, `createdAt`, `createdBy` | Non modifiables | Ignorés | - | - |

Les longueurs sont mesurées sur la valeur reçue, avant nettoyage, comme en CUS-1.

Données nouvelles : date et auteur du dernier changement, vides pour une fiche jamais modifiée.

## Endpoints

Tous **tenant-scoped**, `OWNER` et `MANAGER`. `X-Store-Id` est ignoré. Aucune requête ne porte de `tenantId` et aucune réponse ne le renvoie.

| Endpoint | Succès | Erreurs propres |
|---|---|---|
| `PUT /api/customers/{customerId}` | 200, client | 404 `CUSTOMER_NOT_FOUND` ; 422 (codes du tableau « Données ») ; 409 `CUSTOMER_PHONE_ALREADY_EXISTS`, `CUSTOMER_ALREADY_UP_TO_DATE`, `CONCURRENT_MODIFICATION` |
| `POST /api/customers/{customerId}/deactivation` (sans corps) | 200, client | 404 `CUSTOMER_NOT_FOUND` ; 409 `CUSTOMER_ALREADY_INACTIVE`, `CONCURRENT_MODIFICATION` |
| `POST /api/customers/{customerId}/reactivation` (sans corps) | 200, client | 404 `CUSTOMER_NOT_FOUND` ; 409 `CUSTOMER_ALREADY_ACTIVE`, `CONCURRENT_MODIFICATION` |

- **Corps de modification :** `{"type": "COMPANY", "name": "...", "phone": "+221771234567", "email": null, "address": null, "city": "Thiès", "taxIdentifier": null, "note": null, "version": 3}`.
- **Réponse :** la forme de CUS-1, sans champ nouveau.
- **Erreurs communes :** 400 `VALIDATION_FAILED` ; 401 `TENANT_NOT_RESOLVED` ; 403 `ACCESS_DENIED` ; 409 `ORGANIZATION_<STATE>`, `DATA_INTEGRITY_VIOLATION`.
- **Ordre des contrôles :** 401, 403, 400, puis 404, 422, état de l'organisation, version, « sans changement » ou « déjà », unicité du téléphone.

## Hors périmètre

- Modification du code, suppression physique.
- Fusion de doublons, échange de numéros entre deux fiches en une opération.
- Modification ou désactivation en masse, y compris par import (CUS-5).
- Historique des anciennes valeurs, consultation de la trace, motif de désactivation.
- Contacts (CUS-3), accès `STAFF` (CUS-4), conditions et blocage de crédit (CUS-6).
- Effets d'une désactivation sur les ventes, les règlements et les soldes (tickets `sales` et `cash`).
- Anonymisation (Q10 de la présentation).
- Écrans front (`quine-erp-front`).

## Précautions pour les tickets suivants

- **CUS-3 :** dire ce que devient le passage de `COMPANY` à `INDIVIDUAL` quand la fiche a des contacts.
- **CUS-4 :** les clients inactifs sont absents de la recherche en caisse.
- **CUS-5 :** l'import ignore un client existant, actif ou non. Il ne modifie et ne réactive rien.
- **`sales` :** un client inactif ne reçoit plus de nouvelle vente mais peut régler ses dettes. Une vente fige le nom et l'identifiant fiscal : corriger la fiche ne réécrit pas le passé.

## Points laissés à l'Architecte

- **Écriture :** `CustomerRepository` n'a que `add`. La mise à jour doit traduire `uk_customers_tenant_phone` en `CUSTOMER_PHONE_ALREADY_EXISTS`, y compris en concurrence (AC 18, 19).
- **Unicité :** le contrôle préalable ne doit pas compter le numéro du client lui-même, et passe après la version et « sans changement ».
- **Version :** reprendre la convention « Client-supplied version » (`CLAUDE.md`, `catalog-C2.md`).
- **`CUSTOMER_ALREADY_UP_TO_DATE` :** confirmer le nom, sur le modèle de `PRODUCT_ALREADY_UP_TO_DATE`.
- **Journaux :** la protection prévue en CUS-1 contre la fuite du numéro doit aussi couvrir la mise à jour ; même précaution pour le nouveau DTO et la nouvelle commande.
- **Trace :** nouvelle migration `V2` du schéma `customer` (`V1` non modifiée), colonnes sans valeur pour les lignes existantes, auteur via `CurrentActorProvider`.
- **Sécurité :** déclarer les nouvelles routes `PUT` et `POST` dans `SecurityConfiguration`, sinon `OWNER` seul.

## Definition of Done

- Les critères 1 à 37 sont couverts par des tests (domaine, handlers, contrôleur, `*IT` PostgreSQL), lancés et verts, `*IT` compris.
- `*IT` : mise à jour et version, code et date de création inchangés, unicité et libération du téléphone, concurrence (AC 18, 19, 25, 32), recherche après modification, filtre de statut, isolation de deux tenants. Le test cross-store n'est pas requis (agrégat tenant).
- Bout en bout dans `bootstrap` : `OWNER` et `MANAGER` autorisés, `STAFF` 403, autre tenant 404, organisation non active.
- La garde des contraintes de DTO couvre le nouveau DTO.
- Collection Postman (dossier « Customers », sans identifiants secrets) et `CLAUDE.md` à jour.
- Front informé : renvoyer tous les champs (un champ omis est effacé), `type` et `version` compris ; relire après `CONCURRENT_MODIFICATION` ; traiter `CUSTOMER_ALREADY_*` comme « état voulu atteint ».

## Questions au product owner

**Q1. Le type (particulier ou entreprise) est-il modifiable après la création ?**
- **A (recommandée)** : oui. Une erreur de saisie se corrige, d'autant que le type vaut « particulier » par défaut à la création. CUS-3 réglera le cas des contacts.
- B : non. Il faudrait désactiver la fiche et en créer une autre, sans pouvoir reprendre son code, ni son téléphone sans l'effacer d'abord.

**Q2. Faut-il savoir qui a modifié, désactivé ou réactivé un client en dernier, et quand ?** Une trace non enregistrée dès maintenant ne pourra pas être reconstituée.
- **A (recommandée)** : oui, seulement la date et l'auteur du dernier changement, enregistrés sans être affichés. La présentation des modules (section 3.3) conseille de tracer tôt les changements sensibles, et un client désactivé ne recevra plus de ventes.
- B : non, comme pour les produits en CAT-C2. Le critère 37 et la migration disparaissent.
- C : un journal complet avec anciennes et nouvelles valeurs (effort nettement supérieur, et il conserverait des données personnelles).

## Décisions du product owner

- **Q1 :** le type reste modifiable (option A).
- **Q2 :** on enregistre la date et l'auteur du dernier changement, sans les afficher (option A).

## Validation Architecte (CUS-2)

### Verdict
**Validé. Le développement peut commencer.** Aucun critère (1 à 37) n'est à modifier et aucune décision du product owner n'est nécessaire. J'ai seulement lu le code : rien n'a été modifié, compilé ni exécuté.

Module : `customer`, agrégat **tenant**. Seul autre module touché : `bootstrap` (sécurité et tests). Pas de changement dans `shared`, `web-shared`, `QuineApplication`, `CustomerApiExceptionHandler` ni dans les pom.

Racine des chemins : `/Users/khazim/Documents/quine-erp`. Ticket : `/Users/khazim/Documents/quine-erp/docs/tickets/cus-2.md` (non suivi par git aujourd'hui).

### Pièges à traiter

1. **Pré-contrôle du téléphone : exclure le client en base, pas seulement comparer à l'ancien numéro.** Deux enregistrements simultanés de la même fiche, avec le même nouveau numéro : si le premier valide avant le pré-contrôle du second, un simple `existsByPhone` trouve le numéro du client lui-même et répond `CUSTOMER_PHONE_ALREADY_EXISTS` au lieu de `CONCURRENT_MODIFICATION` (AC 25).
2. **`type` absent à la modification.** `CustomerType.parse(null)` renvoie `INDIVIDUAL`. Le DTO porte `@NotNull`, et la commande fait en plus `requireNonNull(type)` (AC 6).
3. **Ordre des valeurs et du 404.** La création construit les valeurs d'abord. La modification doit charger le client d'abord (AC 33).
4. **Transaction dans les tests.** `update` exige une transaction : les `*IT` qui instancient les handlers à la main les appellent dans un `TransactionTemplate`.

### Domaine (`customer/src/main/java/com/zim/customer/domain`)

- `model/LastChange` (nouveau) : `record LastChange(Instant at, ActorId by)`, les deux obligatoires.
- `model/Customer` :
  - `details` et `status` ne sont plus `final` ; ajouter `lastChange` (`null` tant que la fiche n'a pas changé) ;
  - `reconstitute(..., createdBy, LastChange lastChange, long version)` (seul appelant : le mapper) ;
  - l'agrégat n'incrémente jamais `version`, c'est JPA.

```java
public void changeDetails(long expectedVersion, CustomerDetails details,
    ActorId actor, UUID eventId, Instant at)
public void deactivate(ActorId actor, UUID eventId, Instant at)
public void reactivate(ActorId actor, UUID eventId, Instant at)
```

Toutes les règles sont vérifiées avant la première affectation. `changeDetails` vérifie la version, puis `this.details.equals(details)` : l'égalité des records porte déjà sur les valeurs normalisées (AC 10). Le statut n'entre pas en compte (AC 11).

| Règle (`rule/`) | Code |
|---|---|
| `CustomerVersionMustBeCurrentRule(long currentVersion, long expectedVersion)` | `CONCURRENT_MODIFICATION`, même message que `ProductVersionMustBeCurrentRule` |
| `CustomerDetailsMustChangeRule(boolean unchanged)` | `CUSTOMER_ALREADY_UP_TO_DATE` (**nom confirmé**) |
| `CustomerMustNotBeAlreadyInactiveRule(CustomerStatus status)` | `CUSTOMER_ALREADY_INACTIVE` |
| `CustomerMustNotBeAlreadyActiveRule(CustomerStatus status)` | `CUSTOMER_ALREADY_ACTIVE` |

- `event/` : `CustomerDetailsUpdated`, `CustomerDeactivated`, `CustomerReactivated`, champs `(eventId, customerId, tenantId, code, type, occurredAt)` comme `CustomerCreated`, sans donnée personnelle ni auteur. Types `customer.customer-details-updated.v1`, `customer.customer-deactivated.v1`, `customer.customer-reactivated.v1`.
- `repository/CustomerRepository` :

```java
/** Returns the saved customer with its new version. */
Customer update(Customer customer);

boolean existsByPhoneOnAnotherCustomer(
    TenantId tenantId, PhoneNumber phone, CustomerId customerId);
```

`existsByPhone` reste utilisé par la création.

### Application (`.../customer/application`)

- `command/UpdateCustomerCommand(tenantId, actorId, customerId, type, name, phone, email, address, city, taxIdentifier, note, expectedVersion)`, avec `toString()` limité à `tenantId` et `customerId`.
- `command/DeactivateCustomerCommand` et `ReactivateCustomerCommand(tenantId, actorId, customerId)`.
- `handler/UpdateCustomerHandler`, `DeactivateCustomerHandler`, `ReactivateCustomerHandler` : dépendent de `CustomerRepository`, `TenantActivity`, `EventIdGenerator`, `ClockProvider`, `DomainEventPublisher`. Aucun nouveau port. `CustomerResult` est inchangé.

**Ordre impératif de la modification**
1. `findById(tenant, id)`, sinon `CustomerNotFoundException`.
2. Objets valeur : type, nom, téléphone, e-mail, adresse, ville, identifiant fiscal, note (422).
3. `tenantActivity.requireActive`.
4. `customer.changeDetails(...)` (version, puis sans changement).
5. Si le téléphone n'est pas `null` : `CustomerPhoneMustBeUniqueRule(existsByPhoneOnAnotherCustomer(...))`.
6. `saved = customers.update(customer)`.
7. `events.publish(customer.pullDomainEvents())` (les événements sont sur `customer`, pas sur `saved`).
8. `CustomerResult.from(saved)`.

Désactivation et réactivation : étapes 1, 3, action, 6, 7, 8.

L'étape 5 doit précéder l'étape 6. Tant que l'entité JPA n'est pas modifiée, la requête de pré-contrôle ne déclenche aucun flush non traduit.

### Infrastructure

**Migration** `customer/src/main/resources/db/migration/customer/V2__add_customer_last_change.sql` (`V1` non modifiée) :

```sql
ALTER TABLE customer.customers
  ADD COLUMN updated_at TIMESTAMPTZ,
  ADD COLUMN updated_by UUID,
  ADD CONSTRAINT ck_customers_last_change
    CHECK ((updated_at IS NULL) = (updated_by IS NULL));
```

Colonnes vides pour les lignes existantes, aucun rattrapage, pas de clé étrangère vers `identity`. Les colonnes ajoutées sont nullables, donc sans réécriture de table.

**`persistence/entity/CustomerEntity`**
- Champs `updatedAt` et `updatedBy` avec leurs accesseurs, ajoutés au constructeur.
- `updatable = false` sur `tenant_id`, `code`, `created_at`, `created_by`.
- `void apply(CustomerEntity changed)` copie seulement `type`, `name`, `phone`, `email`, `address`, `city`, `taxIdentifier`, `note`, `status`, `updatedAt`, `updatedBy`. Cela évite une signature de onze chaînes.
- Les colonnes `name_search` et `city_search` restent non mappées. PostgreSQL les recalcule à l'`UPDATE` (AC 13).

**`mapper/CustomerPersistenceMapper`** : `toEntity` écrit la dernière modification (`null` à la création) et ne passe toujours pas la version. `toDomain` construit `LastChange` si `updatedAt` n'est pas `null`.

**`repository/SpringDataCustomerRepository`** : `boolean existsByTenantIdAndPhoneAndIdNot(UUID tenantId, String phone, UUID id);`. La recherche `select c.*` ne change pas.

**`adapteur/CustomerRepositoryAdapter`** : extraire la traduction actuelle de `add` dans `save(Runnable)`, utilisée par `add` et `update`.

```java
@Override
public Customer update(Customer customer) {
  CustomerEntity entity = repository
      .findByIdAndTenantId(customer.id().value(), customer.tenantId().value())
      .filter(found -> found.getVersion() == customer.version())
      .orElseThrow(() -> new ObjectOptimisticLockingFailureException(
          CustomerEntity.class, customer.id().value()));
  entity.apply(mapper.toEntity(customer));
  // Through the repository, so that Spring translates the failure.
  save(repository::flush);
  return mapper.toDomain(entity);
}
```

- **Téléphone en concurrence (AC 18, 19)** : la seconde écriture attend sur l'index unique puis échoue sur `uk_customers_tenant_phone`, traduite en `CUSTOMER_PHONE_ALREADY_EXISTS`. Le chemin création traduit déjà la même contrainte.
- **Même fiche (AC 25, 32)** : `@Version`, déjà en place, donne `OptimisticLockingFailureException`, déjà mappée en 409 `CONCURRENT_MODIFICATION` par `GenericExceptionAdvice`.

**`configuration/CustomerConfiguration`** : trois beans enveloppés par `transactional(...)` avec l'attribut par défaut, comme `catalog`.

### Présentation et sécurité

`CustomerController` : `@PutMapping("/{customerId}")`, `@PostMapping("/{customerId}/deactivation")`, `@PostMapping("/{customerId}/reactivation")` (sans corps), 200 `CustomerResponse`. Un appel à `currentTenant()` et un à `currentActor()` par requête.

```java
public record UpdateCustomerRequest(
    @NotNull String type,
    @NotBlank @Size(max = 200) String name,
    @Size(max = 30) String phone,
    @Size(max = 254) String email,
    @Size(max = 250) String address,
    @Size(max = 100) String city,
    @Size(max = 50) String taxIdentifier,
    @Size(max = 1000) String note,
    @NotNull Long version
) {
  /** Personal data must not reach a log through this record. */
  @Override
  public String toString() {
    return "UpdateCustomerRequest";
  }
}
```

Les champs en trop sont ignorés (AC 3). Les trois contraintes ont un texte figé.

`bootstrap/src/main/java/com/zim/quine/security/SecurityConfiguration.java`, avant `anyRequest()` (sinon `MANAGER` reçoit 403) :

```java
.requestMatchers(HttpMethod.PUT, "/api/customers/*")
.hasAnyRole(OWNER, MANAGER)
.requestMatchers(HttpMethod.POST,
    "/api/customers/*/deactivation",
    "/api/customers/*/reactivation")
.hasAnyRole(OWNER, MANAGER)
```

### Données personnelles dans les journaux

- `logServerErrorDetail: false` est posé sur toute la source de données (`bootstrap/src/main/resources/application.yaml`) : la mise à jour est déjà couverte. Il reste à le prouver par un test.
- `toString()` redéfini sur le nouveau DTO et la nouvelle commande.
- Recommandé, petit correctif d'un manque hérité de CUS-1 : redéfinir aussi `toString()` sur `CustomerResponse`, que Spring MVC écrit dans ses journaux au niveau `DEBUG`.
- Comme en CUS-1, la règle vaut pour les journaux **de l'application**. Le journal du serveur PostgreSQL contient la ligne `DETAIL` lors d'une collision concurrente (`log_error_verbosity=terse` en production, hors périmètre).

### Multi-tenancy
Toutes les lectures, le pré-contrôle et la relecture avant écriture filtrent par `tenantId`, issu de l'authentification. Le client d'un autre tenant donne le même 404. La contrainte d'unicité reste `(tenant_id, phone)`. `X-Store-Id` est ignoré et le test cross-store n'est pas requis.

### Précisions sur les critères (aucun ne change)
- **AC 24** : une version non numérique donne 400 « Request body is missing or malformed ». Une valeur négative ou jamais émise donne 409. Pas de `@Min`, qui n'a pas de texte figé.
- **AC 22** : la version est contrôlée avant « sans changement », l'ordre des étapes ci-dessus le garantit.
- **AC 37** : un refus annule la transaction et les règles précèdent toute affectation, la trace reste donc intacte.

### Tests requis
- **Domaine** (nouveau `CustomerTest`) : chaque règle ; version avant sans changement ; normalisation (AC 10, y compris casse et accents du nom et de la ville comme changements) ; fiche inactive modifiable ; agrégat intact et aucun événement après refus ; trace ; événements sans donnée personnelle.
- **Handlers** (`CustomerHandlersTest`) : le dépôt en mémoire renvoie des copies et incrémente la version ; ordre 404, 422, état, version, sans changement, téléphone ; numéro conservé ; rien d'écrit ni publié après refus ; `toString` de la commande.
- **Contrôleur** (`CustomerControllerTest`) : réponse sans `updatedAt` ni `updatedBy` ; champs ignorés ; champs effacés par absent, `null` et blanc ; `type` absent ou `null` (400) contre vide (422) ; `version` absente ; longueurs ; 404 ; 409.
- **Garde DTO** : inchangée, couvre le nouveau DTO.
- **`*IT` `customer`** (`CustomerPersistenceIT` et nouveau `CustomerConcurrencyIT`, modèle `ProductConcurrencyIT`) :
  - mise à jour et version, `code`, `created_at`, `created_by` inchangés, `updated_*` écrits ;
  - téléphone libéré puis réattribué (AC 17), conservé (AC 16), pris par un inactif (AC 28), identique chez un autre tenant (AC 20) ;
  - recherche, ville et tri après modification ; filtre de statut ; isolation de deux tenants ;
  - AC 18 et 19 : barrière **après** le pré-contrôle (dépôt décorateur), pour forcer le passage par la contrainte, et vérifier le code exact ;
  - AC 25 et 32 : barrière après la lecture, plusieurs tours ;
  - même fiche, même version, même nouveau numéro, le premier validant avant le pré-contrôle du second : `CONCURRENT_MODIFICATION`.
- **`bootstrap`** :
  - `QuineApplicationIT` : doublon provoqué par `repository.update` (dans un `TransactionTemplate`), numéro absent de la sortie capturée ;
  - `AuthenticationEndToEndIT` : `OWNER` et `MANAGER` sur les trois routes, `STAFF` 403, autre tenant 404, jeton plateforme 401, organisation non active 409, `updated_by` vérifié en base.
- Les `*IT` se lancent explicitement (Docker requis).

### Documentation
Dossier « 11. Customers » de `docs/postman/quine-erp-organization.postman_collection.json` et paragraphe `customer` de `CLAUDE.md`, comme prévu par la Definition of Done.

### Risques et limites
- La trace ne garde que le dernier changement : modifier un client inactif efface qui l'a désactivé. C'est conforme à la décision Q2 ; conserver cet auteur demanderait un autre ticket.
- `CustomerDetails` et `CustomerResult` gardent un `toString` complet : ne jamais les passer à un journal.

### Décisions du product owner
Aucune.
