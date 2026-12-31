# CAT-C2 : Modifier, désactiver, réactiver et rechercher les produits

- **Statut :** décisions PO prises le 2026-12-31 (ci-dessous) ; validé par l'Architecte avec les précisions de la dernière section, qui priment sur le reste du ticket.
- **Décisions PO du 2026-12-31 :** les six recommandations Q1 à Q6 sont acceptées : unité modifiable ; seconde modification concurrente refusée (version) ; recherche sans tenir compte des accents ; liste sans filtre = tous les produits ; produit inactif modifiable ; pas de trace côté tenant en C2.
- **Workflow :** BA → Architecte → Développeur → Lead Developer.
- **Sources :** `catalog-C1.md` (dont les corrections de l'Architecte), `catalog-C8.md`, `CLAUDE.md`, code de `catalog/`.

## Titre

Faire vivre les produits du catalogue d'un tenant

## Contexte / Pourquoi

C1 permet de créer et de consulter un produit, mais pas de le corriger. Une faute dans un nom reste définitive, une référence abandonnée reste mélangée aux autres, et retrouver un produit oblige à parcourir les pages. C2 permet de corriger, de retirer sans supprimer, de remettre en service et de retrouver.

C2 doit précéder C8 (import en masse) : aucune suppression n'existant, c'est le seul moyen de rattraper un produit mal importé.

## Acteur(s)

- `OWNER` et `MANAGER` : modifient, désactivent, réactivent, recherchent (accès proposé par le découpage de C1).
- `STAFF` : aucun accès.

## User stories

- En tant qu'`OWNER` ou `MANAGER`, je veux corriger le nom, la description ou l'unité d'un produit, afin que le catalogue reste juste.
- En tant qu'`OWNER` ou `MANAGER`, je veux désactiver un produit que nous n'utilisons plus, afin de le distinguer des références en service sans perdre son historique.
- En tant qu'`OWNER` ou `MANAGER`, je veux réactiver un produit, afin de reprendre une référence sans la recréer.
- En tant qu'`OWNER` ou `MANAGER`, je veux chercher un produit par SKU ou par nom et filtrer par statut, afin de le trouver vite et d'éviter les doublons.

## Critères d'acceptation

### Modification

1. **Nominal.** Given un produit du tenant, when un `OWNER` ou un `MANAGER` change son nom ou sa description, then 200 avec les nouvelles valeurs. SKU, statut et date de création sont inchangés.
2. **Description retirée.** Given un produit avec description, when la modification envoie une description absente ou blanche, then le produit n'a plus de description.
3. **Unité [Q1].** Given une autre unité de la liste, then elle est enregistrée. Given une unité hors liste, then 422 `INVALID_UNIT`.
4. **Valeurs refusées.** Given un nom absent, vide ou trop long, then 400 `VALIDATION_FAILED`. Given un nom ou une description au contenu interdit, then 422 `INVALID_PRODUCT_NAME` ou `INVALID_PRODUCT_DESCRIPTION`. Dans tous les cas, rien ne change.
5. **Entrée ignorée.** Given un corps contenant `sku`, `status`, `tenantId` ou `productId`, then ces valeurs n'ont aucun effet.
6. **Aucun changement.** Given des valeurs identiques à celles enregistrées, après normalisation, then 409 `PRODUCT_ALREADY_UP_TO_DATE`.
7. **Modification concurrente [Q2].** Given deux personnes ont lu le même produit et que la première l'a modifié, when la seconde enregistre, then 409 `CONCURRENT_MODIFICATION` et les valeurs de la première sont conservées.
8. **Produit inactif [Q5].** Given un produit `INACTIVE`, when on le modifie, then la modification est acceptée et il reste `INACTIVE`.

### Désactivation et réactivation

9. **Désactivation.** Given un produit `ACTIVE`, then 200 et il devient `INACTIVE`. Il reste consultable et son SKU reste réservé.
10. **Désactivation répétée.** Given un produit `INACTIVE`, then 409 `PRODUCT_ALREADY_INACTIVE`.
11. **Réactivation.** Given un produit `INACTIVE`, then 200 et il redevient `ACTIVE`, avec les mêmes informations.
12. **Réactivation répétée.** Given un produit `ACTIVE`, then 409 `PRODUCT_ALREADY_ACTIVE`.
13. **SKU d'un produit inactif.** Given `CIMENT-50KG` est inactif, when on crée ce SKU, then 409 `PRODUCT_SKU_ALREADY_EXISTS`.

### Recherche et filtre

14. **Par SKU ou nom.** Given `q=ciment`, then sont renvoyés les produits dont le SKU ou le nom contient ce texte, sans tenir compte de la casse ni des accents **[Q3]**, triés par SKU.
15. **Caractères ordinaires.** Given `q` contenant `%` ou `_`, then ils sont cherchés tels quels.
16. **Sans critère.** Given `q` absent ou blanc et aucun `status`, then tous les produits du tenant, actifs et inactifs **[Q4]**.
17. **Filtre.** Given `status=ACTIVE` ou `status=INACTIVE`, then seuls ces produits. Combiné avec `q`, les deux critères s'appliquent. `totalElements` compte les résultats filtrés.
18. **Aucun résultat.** Then 200 avec `items` vide.
19. **Paramètre invalide.** Given un `status` inconnu, ou un `q` trop long ou contenant un caractère de contrôle, then 400 `VALIDATION_FAILED`, sans écho de la valeur.

### Accès, isolation et état

20. **Produit d'un autre tenant.** Given un produit de B, when A le modifie, le désactive ou le réactive, then 404 `PRODUCT_NOT_FOUND`, identique (hors `timestamp`) à un identifiant inconnu, et rien ne change chez B.
21. **Recherche isolée.** Given un SKU ou un nom présent seulement chez B, when A le cherche, then aucun résultat.
22. **Refus d'accès.** Sans authentification : 401 `TENANT_NOT_RESOLVED`. `STAFF` : 403 `ACCESS_DENIED`.
23. **Organisation non `ACTIVE`.** Given une demande valide, then 409 `ORGANIZATION_<STATE>`, lectures comprises, et rien n'est écrit.

## Règles métier

- Le SKU, le tenant et la date de création ne changent jamais.
- La modification applique les mêmes règles de nom, description et unité que la création (C1).
- La modification remplace l'ensemble nom, description, unité : une description non envoyée est retirée.
- Un produit est `ACTIVE` ou `INACTIVE`. Seules la désactivation et la réactivation changent ce statut.
- Aucune action n'est sans effet silencieux : une répétition ou une modification sans changement est refusée. Le front traite les codes `PRODUCT_ALREADY_*` comme « état voulu déjà atteint ».
- Désactiver ne supprime rien et ne libère pas le SKU. Les tranches suivantes devront dire qu'un produit inactif ne peut pas être mis en vente (C5) et n'apparaît pas au `STAFF` (C7).
- La désactivation et la réactivation ne demandent pas la version lue. Elles comptent comme un changement : une modification préparée avant elles est refusée **[Q2]**.
- Modification, désactivation et réactivation sont des faits métier que d'autres contextes pourront consommer (avec le tenant).

## Endpoints proposés

Tous **tenant-scoped**, `OWNER` et `MANAGER`. `X-Store-Id` est ignoré.

| Endpoint | Succès | Erreurs propres |
|---|---|---|
| `PUT /api/products/{productId}` | 200, produit | 404 `PRODUCT_NOT_FOUND` ; 422 `INVALID_PRODUCT_NAME`, `INVALID_PRODUCT_DESCRIPTION`, `INVALID_UNIT` ; 409 `PRODUCT_ALREADY_UP_TO_DATE`, `CONCURRENT_MODIFICATION` |
| `POST /api/products/{productId}/deactivation` | 200, produit | 404 `PRODUCT_NOT_FOUND` ; 409 `PRODUCT_ALREADY_INACTIVE` |
| `POST /api/products/{productId}/reactivation` | 200, produit | 404 `PRODUCT_NOT_FOUND` ; 409 `PRODUCT_ALREADY_ACTIVE` |
| `GET /api/products?q=&status=&page=&size=` | 200 `{items, page, size, totalElements}` | 400 `VALIDATION_FAILED` sur `q`, `status`, `page`, `size` |

- Corps de modification : `{"name": "Ciment 50 kg CPJ 35", "description": null, "unit": "BAG", "version": 3}`.
- **[Q2]** La réponse produit (création, détail, liste, actions) gagne un champ `version`, que le client renvoie à la modification. C'est la première convention de version fournie par le client sur la plateforme.
- `q` : mêmes principes que la liste plateforme des organisations (bords retirés, blanc = absent), 200 caractères au plus.
- `status` : `ACTIVE` ou `INACTIVE`, écriture exacte.
- Erreurs communes : 400, 401, 403, 409 (`ORGANIZATION_<STATE>`, `CONCURRENT_MODIFICATION`, `DATA_INTEGRITY_VIOLATION`), comme en C1.
- **Ordre des contrôles** (aligné sur C1, K1) : 401, 403, 400, puis 404, 422, état de l'organisation, règles du produit (version, puis « déjà » ou « sans changement »).
- Les nouvelles routes `PUT` et `POST` sont à lister dans `SecurityConfiguration`, sinon `OWNER` seul.

## Hors périmètre

- Modification du SKU, suppression physique.
- Modification, désactivation ou mise à jour en masse, y compris par import.
- Recherche dans la description, recherche par mots dans le désordre ou approximative, choix du tri, compteurs par statut.
- Historique et audit côté tenant **[Q6]**.
- Catégories (C3), prix (C4, C6), offres par boutique et accès `STAFF` (C5, C7), stock et ventes.
- Écrans front (`quine-erp-front`).

## Dépendances

- **Dépend de C1**, fusionnée. Ne dépend ni des boutiques, ni des prix, ni des catégories.
- Suivants : C8, puis C4 (ordre retenu pour C8). C3 reste libre après C2.

### Effet sur C8

- **Aucune colonne ni règle de fichier ne change.** C2 réutilise les règles de valeur de C1, l'import aussi.
- **Correction après import :** nom, description et unité **[Q1]** se corrigent produit par produit. Il n'y a pas de correction en masse.
- **SKU erroné :** non modifiable. On désactive le produit et on crée le bon SKU. Le mauvais reste réservé.
- **Ré-import :** un SKU existant reste ignoré, actif ou non. Un ré-import n'écrase pas une correction faite en C2 et ne réactive rien.
- **Unité, si le PO la rend immuable (Q1 = B) :** une unité erronée dans un fichier ne se corrigerait qu'en abandonnant le SKU. La vérification avant import deviendrait la seule protection.
- **Technique :** le test C8 du produit inactif pourra passer par la désactivation. Points de contact à la fusion : repository produit, `CatalogConfiguration`, `SecurityConfiguration`, Postman, `CLAUDE.md`. L'insertion par lots de C8 devra rester compatible avec la version.

## Points laissés à l'Architecte

- **Version [Q2] :** champ dans le corps ou en-tête (`If-Match`) ; code et message quand elle manque ; contrainte de DTO avec texte figé. La colonne `version` existe déjà, mais l'agrégat ne la porte pas. La convention retenue est à inscrire dans `CLAUDE.md`, car les tranches prix la reprendront.
- **`PRODUCT_ALREADY_UP_TO_DATE` :** confirmer le nom du code. Le précédent est `USER_ALREADY_HAS_ROLE`.
- **Recherche [Q3] :** moyen d'ignorer les accents et index nécessaire.
- Forme de la réponse des deux actions, et noms des événements.

## Questions au product owner

**Q1. L'unité est-elle modifiable après la création ?** Aujourd'hui, il n'existe ni stock ni vente.
- **A (recommandée)** : oui en C2. La première tranche stock ou vente devra la verrouiller dès que le produit est utilisé.
- B : jamais. Plus simple, mais une erreur oblige à abandonner le SKU, qui n'est jamais réattribué.

**Q2. Deux personnes modifient le même produit : que se passe-t-il ?**
- **A (recommandée)** : la seconde est refusée et doit relire le produit. Le front doit renvoyer la version lue.
- B : la dernière écriture l'emporte, sans avertissement. Pas de version dans l'API.

**Q3. La recherche ignore-t-elle les accents ?**
- **A (recommandée)** : oui, « beton » trouve « Béton ».
- B : non, seule la casse est ignorée. Moins coûteux, mais des produits existants semblent absents.

**Q4. Que montre la liste sans filtre de statut ?**
- **A (recommandée)** : tous les produits, comme aujourd'hui. L'écran peut filtrer sur `ACTIVE` par défaut.
- B : les actifs seulement. Le comportement de la liste C1 change.

**Q5. Peut-on modifier un produit inactif ?**
- **A (recommandée)** : oui, par exemple pour le corriger avant de le réactiver.
- B : non, il faut d'abord le réactiver (un code de refus s'ajoute).

**Q6. Faut-il savoir qui a modifié, désactivé ou réactivé un produit, et quand ?** Une trace non enregistrée dès C2 ne pourra pas être reconstituée.
- **A (recommandée)** : non pour C2. L'audit côté tenant arrive avec les prix (C4).
- B : oui, seulement la date et l'auteur du dernier changement.
- C : oui, un journal complet dès C2 (effort nettement supérieur).

## Validation Architecte (CAT-C2)

**Verdict :** ticket faisable, conception validée avec les précisions du §1, qui priment sur le reste du ticket. Les décisions PO Q1 à Q6 ne sont pas rouvertes. Aucune question ne bloque le développement.

**Ce qui est vérifié :** lecture du code de `feature/catalog-c1` ; la fonction SQL et la colonne générée du §5 (hors Flyway et Hibernate) essayées sur des conteneurs jetables `postgres:17` et `postgres:17-alpine`, sans réseau, arrêtés ensuite. La stack de développement et sa base n'ont pas été touchées. Aucun build ni test Java lancé. Les comportements non vérifiés sont signalés « à prouver ».

### 1. Précisions et corrections au ticket

| # | Point | Décision |
|---|---|---|
| K1 | AC7 et AC6 | La version est contrôlée avant « sans changement ». Renvoyer la même modification après un succès donne donc 409 `CONCURRENT_MODIFICATION`, pas `PRODUCT_ALREADY_UP_TO_DATE`. Le front relit le produit. |
| K2 | Actions concurrentes | Deux désactivations (ou réactivations) réellement simultanées : une réussit, l'autre reçoit `CONCURRENT_MODIFICATION`, même sans envoyer de version. Un nouvel essai donne `PRODUCT_ALREADY_INACTIVE`. Ce code s'applique donc aussi aux deux actions, alors que leur ligne du tableau ne le cite pas. |
| K3 | AC14, « sans accents » | Sont repliés : la casse, les accents (diacritiques U+0300 à U+036F après décomposition NFD), `œ`, `æ`, `ß`, `ø`, `đ`, `ł`, et les espaces insécables (lues comme des espaces). La ponctuation n'est pas repliée : une apostrophe typographique ne correspond pas à `'`. |
| K4 | AC14, `q` | Un `q` qui ne contient que des signes diacritiques donne une page vide, pas tout le catalogue. |
| K5 | AC19 | `status=` (vide) est une valeur inconnue : 400. `q=` (vide) vaut absent. |
| K6 | AC4 | Comme en C1 (K3), la longueur est mesurée sur la valeur brute : 200 caractères suivis d'une espace donnent 400. |
| K7 | AC6, « après normalisation » | La normalisation est celle des value objects (`strip()`, description blanche absente). Une différence de fin de ligne ou de forme Unicode (NFC, NFD) à l'intérieur d'une valeur est un changement. |

### 2. Points laissés à l'Architecte

**A1. Version : dans le corps, pas en `If-Match`.**
- `If-Match` demanderait `ETag`, 412 et 428, et de nouveaux mappings dans `web-shared`. Le corps suit la validation des DTO existante.
- Champ `Long version` avec `@NotNull` (texte figé « must not be null »).
- Absente ou `null` : 400 `VALIDATION_FAILED`, `version: must not be null`. Pas de code propre.
- Non numérique : 400 « Request body is missing or malformed ».
- Périmée, ou valeur jamais émise (négative comprise) : 409 `CONCURRENT_MODIFICATION`. Pas de `@Min`, qui n'a pas de texte figé.
- Le traitement par Jackson d'un nombre décimal (`3.7`) n'est pas vérifié. Ne rien configurer.
- L'agrégat porte `long version` : 0 à la création, valeur lue à la reconstitution. Il ne l'incrémente jamais, c'est JPA.
- Deux protections, même code :
- version envoyée différente de la version lue : règle métier dans l'agrégat ;
- écriture entre la lecture et le flush : `@Version`, puis `OptimisticLockingFailureException`, déjà mappée par `GenericExceptionAdvice`.
- La règle reprend le message du mapping générique, pour que les deux chemins soient indiscernables.

**A2. Code : `PRODUCT_ALREADY_UP_TO_DATE` est confirmé.** Il suit la famille `..._ALREADY_...` (état voulu atteint), comme `USER_ALREADY_HAS_ROLE`.

**A3. Recherche : colonne générée par PostgreSQL, sans extension.**

| Option | Décision |
|---|---|
| Extension `unaccent` | Écartée. Elle est « trusted » (vérifié), mais unique pour toute la base : son schéma dépendrait du premier module qui la crée. `unaccent()` demanderait aussi une enveloppe pour être indexable. |
| Colonne normalisée calculée en Java | Écartée. Elle exige une migration Java ou un rattrapage SQL qui peut diverger du code Java. |
| Fonction `catalog.search_key` et colonne `name_search GENERATED ... STORED` | **Retenue.** Une seule implémentation pour les données et pour `q`, lignes existantes remplies par la migration, aucun privilège d'extension, rien à faire dans le code d'écriture. |

- Le SKU est ASCII : `lower(sku)` suffit côté colonne, `q` passe par `search_key`.
- **Jokers : aucun échappement.** La requête utilise `strpos`, pas `LIKE` : `%`, `_` et `\` sont des caractères ordinaires (AC15). C'est un écart assumé avec la liste plateforme des organisations.
- **Index : aucun nouveau.** `uk_products_tenant_sku (tenant_id, sku)` limite la lecture au tenant. La recherche « contient » parcourt ensuite ses produits, ce qui est acceptable pour quelques milliers (non mesuré). Un index trigramme (`pg_trgm`, extension, requête en `LIKE`) viendrait si une mesure le demande.
- Toute évolution de `search_key` impose de supprimer puis recréer la colonne dans la même migration : PostgreSQL ne recalcule pas les valeurs stockées.

**A4. Réponse des actions :** 200 avec le produit complet, `version` comprise.

**A5. Événements :** `ProductDetailsUpdated`, `ProductDeactivated`, `ProductReactivated` (§3).

### 3. Domaine (`com.zim.catalog.domain`)

**`model.Product`**
- `name`, `description`, `unit`, `status` ne sont plus `final`. `id`, `tenantId`, `sku`, `createdAt` le restent.
- Champ `private final long version`, accesseur `long version()`.
- `create(...)` garde sa signature et pose `version = 0`.
- `reconstitute(...)` reçoit `long version` en dernier paramètre.
- Méthodes, qui contrôlent toutes les règles avant de modifier quoi que ce soit :

```java
public void changeDetails(long expectedVersion, ProductName name,
  ProductDescription description, UnitOfMeasure unit,
  UUID eventId, Instant occurredAt)
public void deactivate(UUID eventId, Instant occurredAt)
public void reactivate(UUID eventId, Instant occurredAt)
```

- `changeDetails` vérifie la version, puis le changement (`equals` sur le nom et l'unité, `Objects.equals` sur la description). Le statut n'entre pas en compte (Q5).

**`rule`**

| Classe | Code | Message |
|---|---|---|
| `ProductVersionMustBeCurrentRule(long currentVersion, long expectedVersion)` | `CONCURRENT_MODIFICATION` | `The resource was modified by another request; reload it and retry` |
| `ProductDetailsMustChangeRule(boolean unchanged)` | `PRODUCT_ALREADY_UP_TO_DATE` | `The product already has these values` |
| `ProductMustNotBeAlreadyInactiveRule(ProductStatus status)` | `PRODUCT_ALREADY_INACTIVE` | `The product is already inactive` |
| `ProductMustNotBeAlreadyActiveRule(ProductStatus status)` | `PRODUCT_ALREADY_ACTIVE` | `The product is already active` |

**`event`** (records `implements DomainEvent`, sur le modèle de `ProductCreated`)

| Record | Type | Champs |
|---|---|---|
| `ProductDetailsUpdated` | `catalog.product-details-updated.v1` | `eventId, productId, tenantId, sku, unit, occurredAt` |
| `ProductDeactivated` | `catalog.product-deactivated.v1` | `eventId, productId, tenantId, sku, occurredAt` |
| `ProductReactivated` | `catalog.product-reactivated.v1` | `eventId, productId, tenantId, sku, occurredAt` |

**`repository.ProductRepository`** : ajouter `Product update(Product product);`. Elle renvoie le produit enregistré, avec sa nouvelle version, et lève un conflit optimiste si la ligne a changé. Au plus un appel par agrégat et par transaction.

Aucune dépendance framework n'est ajoutée au domaine.

### 4. Application (`com.zim.catalog.application`)

| Élément | Contenu |
|---|---|
| `command.UpdateProductCommand` | `(TenantId tenantId, UUID productId, String name, String description, String unit, long expectedVersion)` |
| `command.DeactivateProductCommand` | `(TenantId tenantId, UUID productId)` |
| `command.ReactivateProductCommand` | `(TenantId tenantId, UUID productId)` |
| `handler.UpdateProductHandler`, `DeactivateProductHandler`, `ReactivateProductHandler` | `ProductResult handle(...)` ; dépendent de `ProductRepository`, `TenantActivity`, `EventIdGenerator`, `ClockProvider`, `DomainEventPublisher` |
| `query.ListProductsQuery` | `(TenantId tenantId, String text, ProductStatus status, int page, int size)` ; `text` et `status` nullables |
| `port.ProductReader` | `ProductPage findPage(TenantId tenantId, String text, ProductStatus status, int page, int size)` |
| `result.ProductResult` | ajoute `long version` en dernier |

Aucun nouveau port.

**Déroulé de la modification** (ordre : 404, 422, état, règles) :
1. `findById(tenantId, productId)`, sinon `ProductNotFoundException`.
2. Construire `ProductName`, `ProductDescription.ofNullable`, `UnitOfMeasure.parse`.
3. `tenantActivity.requireActive`.
4. `product.changeDetails(...)`.
5. `Product saved = products.update(product)`.
6. `events.publish(product.pullDomainEvents())` : les événements sont sur l'instance d'origine, pas sur `saved`.
7. `ProductResult.from(saved)`.

Désactivation et réactivation : étapes 1, 3, action, 5, 6, 7.

`ListProductsHandler` garde son ordre (état puis lecture) et transmet les filtres.

### 5. Infrastructure

**Migration** `catalog/src/main/resources/db/migration/catalog/V2__add_product_name_search.sql`, schéma `catalog`. `V1` n'est pas modifiée.

```sql
CREATE FUNCTION catalog.search_key(value text) RETURNS text
LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
RETURN translate(
  replace(replace(replace(
    lower(regexp_replace(normalize(value, NFD), '[\u0300-\u036f]', '', 'g')),
    'œ', 'oe'), 'æ', 'ae'), 'ß', 'ss'),
  U&'\00F8\0111\0142\00A0\202F\2007', 'odl   ');

ALTER TABLE catalog.products
ADD COLUMN name_search text
GENERATED ALWAYS AS (catalog.search_key(name)) STORED;
```

- **Base de développement (100 produits et plus) :** la colonne est remplie par l'`ALTER TABLE` au démarrage de l'application reconstruite. Aucune manipulation, pas de `docker compose down -v`.
- L'`ALTER TABLE` réécrit la table sous verrou. C'est acceptable tant qu'aucune base déployée n'existe (`docs/conventions-migrations.md`).
- Aucun droit d'extension : il faut seulement créer une fonction dans le schéma `catalog`, dont l'utilisateur de migration est propriétaire.
- Le repli a été vérifié avec une base `en_US.utf8` en UTF-8. `normalize` exige une base UTF-8.
- L'exécution de ce fichier par Flyway est à prouver par les `*IT`.

**Entité et mapper**
- `name_search` **n'est pas mappée** dans `ProductEntity`. `ddl-auto: validate` ignore une colonne en plus.
- `ProductEntity` ajoute `getVersion()` et `apply(String name, String description, String unit, String status)`. Pas d'autre setter.
- `ProductPersistenceMapper.toDomain` passe la version. `toEntity` ne la passe pas (`null` = insertion, comme aujourd'hui).

**`ProductRepositoryAdapter.update`**
1. Relire l'entité par `findByIdAndTenantId`. Dans la transaction, c'est l'instance déjà chargée. Absente : `ObjectOptimisticLockingFailureException`.
2. Si sa version diffère de `product.version()` : même exception.
3. `entity.apply(...)`.
4. `repository.flush()`. Passer par le repository, pas par `EntityManager.flush()`, pour que l'exception soit traduite par Spring.
5. Renvoyer `mapper.toDomain(entity)`, qui porte la version incrémentée.

**Recherche (`SpringDataProductRepository` et `ProductReaderAdapter`)**
- `statuses` vaut le statut demandé, sinon les deux. Cela évite tout paramètre `null`.
- Sans texte : requête dérivée `findByTenantIdAndStatusIn(UUID, Collection<String>, Pageable)`, triée par `sku`.
- Avec texte : requête native, avec `countQuery` de même clause `where` et un `Pageable` **sans tri** (le tri est dans la requête).

```sql
select p.* from catalog.products p
 where p.tenant_id = :tenantId
 and p.status in (:statuses)
 and catalog.search_key(:text) <> ''
 and (strpos(lower(p.sku), catalog.search_key(:text)) > 0
   or strpos(p.name_search, catalog.search_key(:text)) > 0)
 order by p.sku
```

- `findByTenantId` est supprimée si elle n'a plus d'usage.
- L'hydratation de `ProductEntity` depuis `p.*` avec une colonne non mappée est à prouver par l'IT.
- La transaction `readOnly` en `REPEATABLE READ` de la liste est conservée.

**`CatalogConfiguration` :** trois beans de handlers enveloppés par `transactional(...)`.

### 6. Présentation et sécurité

**`ProductController`** (mêmes chemin et advice, un appel à `currentTenant()` par requête)

| Méthode | Route | Succès |
|---|---|---|
| `update` | `@PutMapping("/{productId}")` | 200 `ProductResponse` |
| `deactivate` | `@PostMapping("/{productId}/deactivation")`, sans corps | 200 `ProductResponse` |
| `reactivate` | `@PostMapping("/{productId}/reactivation")`, sans corps | 200 `ProductResponse` |
| `list` | `@GetMapping` avec `q` et `status` facultatifs | 200 `ProductListResponse` |

**DTO**

```java
public record UpdateProductRequest(
  @NotBlank @Size(max = 200) String name,
  @Size(max = 2000) String description,
  @NotBlank String unit,
  @NotNull Long version
) {}
```

`ProductResponse` ajoute `long version` en dernier, dans toutes les réponses produit.

**Paramètres de liste**, contrôlés dans le contrôleur, `InvalidQueryParameterException`, sans écho de la valeur :
1. `status` non `null` et différent exactement de `ACTIVE` ou `INACTIVE` : `status: unknown value`.
2. `q` blanc ou absent : pas de texte ; sinon `strip()`.
3. Caractère de contrôle : `q: must be readable text`.
4. Plus de 200 caractères : `q: must be at most 200 characters`.

**Ordre des contrôles :** 401, 403, 400, puis 404, 422, 409 état, 409 règles (version, puis « déjà » ou « sans changement »).

`CatalogApiExceptionHandler`, `web-shared` et `QuineApplication` ne changent pas : les règles passent par `BusinessRuleViolationException`, déjà en 409.

**`SecurityConfiguration`**, avant `anyRequest()` (le `GET` existant couvre la recherche) :

```java
.requestMatchers(HttpMethod.PUT, "/api/products/*")
.hasAnyRole(OWNER, MANAGER)
.requestMatchers(HttpMethod.POST,
  "/api/products/*/deactivation",
  "/api/products/*/reactivation")
.hasAnyRole(OWNER, MANAGER)
```

### 7. Multi-tenancy et tranches boutique

- Agrégat et routes classés **tenant**. `X-Store-Id` est ignoré et le test cross-store n'est pas requis.
- Toute lecture et écriture est filtrée par `tenantId`, issu de l'authentification. Le produit d'un autre tenant donne le même 404 qu'un identifiant inconnu.
- Dans la requête native, la condition `tenant_id` est hors des parenthèses du `or` : un test d'isolation doit la protéger.
- Pour C5 et C7, rien à construire maintenant. `STAFF` n'obtient aucune route en C2. C7 aura sa propre lecture par boutique, limitée aux produits `ACTIVE`, et pourra réutiliser `search_key`. C5 s'appuiera sur le statut et sur `ProductDeactivated`.

### 8. Tests

| Couche | Tests |
|---|---|
| Domaine (`ProductTest`) | Changement, description retirée, produit inactif modifiable, chaque règle, version avant « sans changement », agrégat intact et aucun événement après un refus, un événement par action |
| Handlers (`ProductHandlersTest`) | AC1 à AC13, AC20, AC23, ordre 404 puis 422 puis état puis règles, rien d'écrit ni publié en cas de refus |
| `InMemoryCatalog` | `update` incrémente la version ; `findById` renvoie une copie ; `findPage` filtre par statut et texte (le repli des accents ne se teste **pas** ici) |
| Web (`ProductControllerTest`) | 200 et forme à 8 champs (le test actuel attend 7), champs ignorés (AC5), version absente, 400 sur `q` et `status` sans écho, 404, 409 |
| Garde DTO | Inchangée, couvre le nouveau DTO |
| `ProductPersistenceIT` | Mise à jour et version, `created_at` et SKU inchangés, recherche (accents dans les deux sens, NFD, casse, `%`, `_`, `\`, ligatures, texte réduit à un diacritique), statut combiné avec `q`, `totalElements`, tri, isolation de deux tenants |
| IT de migration (nouveau) | Sur une base créée via `container()` : Flyway jusqu'à V1, insertion de noms accentués, puis V2 ; la colonne est remplie |
| `ProductConcurrencyIT` | Deux modifications synchronisées après la lecture : un succès, un conflit, valeurs du gagnant conservées. Modification contre désactivation. Version périmée après une désactivation validée |
| `bootstrap` `AuthenticationEndToEndIT` | `MANAGER` 200 sur `PUT` et les deux actions, `STAFF` 403, autre tenant 404, organisation suspendue 409. La boucle « 401 sur toute route » couvre les nouvelles routes sans changement |

Les `*IT` se lancent explicitement (Docker requis).

### 9. Postman et documentation

- Dossier « 10. Catalog — products » : modification, version périmée, sans changement, désactivation, répétition, réactivation, répétition, recherche avec accents, filtre de statut, `status` invalide, `STAFF` en 403. Stocker la `version` de chaque réponse dans une variable.
- `CLAUDE.md`, paragraphe `catalog` : les nouvelles routes, `q` et `status`, la recherche par `catalog.search_key`.
- `CLAUDE.md`, section `Conventions`, ajouter :

> **Client-supplied version** (`docs/tickets/catalog-C2.md`): a resource that two users can edit exposes `version` in every response; the replacing `PUT` sends it back in the body (`@NotNull Long version`; no `ETag`/`If-Match`). The aggregate carries the version and refuses a stale one with 409 `CONCURRENT_MODIFICATION`; JPA `@Version` covers concurrent writes. State actions (deactivation, reactivation) take no version and increment it.

- À transmettre à `quine-erp-front` : renvoyer `version`, relire après `CONCURRENT_MODIFICATION`, traiter `PRODUCT_ALREADY_*` comme atteint.

### 10. Ce que la conception de C8 doit ajuster

Le fond de C8 reste valable (fichier, rapport, routes, migration absente). À reporter dans `catalog-C8.md` :

| Point de C8 | Ajustement |
|---|---|
| « Vérification faite sur `feature/catalog-c1` », « branche C8 part de `main` après la PR #32 » | La branche part de `main` **après la fusion de C2**. |
| « Aucune migration » | Reste vrai. `V2` est prise par C2 : une future migration commence à `V3`. |
| Insertion par lots, §5 | Compatible sans changement : `Product.create` garde sa signature, la version vaut `null` dans l'entité (donc insertion), `name_search` est calculée par la base. Ne jamais mapper cette colonne en écriture ni la citer dans un `INSERT`. |
| `ProductRepository` | Aux deux méthodes de C8 s'ajoute `update`, posée par C2. Fusionner aussi dans `InMemoryCatalog`. |
| AC7 (produit inactif) | Peut être testé par la désactivation au lieu d'une insertion directe. |
| A3, espaces insécables | Inchangé : l'import garde les insécables internes dans les noms. La recherche C2 les lit comme des espaces. |
| Test de durée à 5 000 lignes | Il inclut le calcul de `name_search` pour chaque ligne. |
| `ProductConcurrencyIT`, `CatalogConfiguration`, `SecurityConfiguration`, Postman, `CLAUDE.md` | Points de contact à la fusion. `POST /api/products/imports` n'entre pas en conflit avec les routes de C2. |

### 11. Risques

- Un produit importé ou semé hors API est couvert par la colonne générée : rien à rattraper.
- La requête native est le seul SQL spécifique à PostgreSQL du module : les tests en mémoire ne la couvrent pas, les `*IT` sont indispensables.
- La recherche n'est pas mesurée sur un gros catalogue.
- Le champ `version` s'ajoute à toutes les réponses produit : un client qui refuse les champs inconnus devrait être adapté.
