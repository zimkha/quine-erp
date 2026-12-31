# CAT-C1 : Créer et consulter les produits du catalogue d'un tenant

- **Statut :** décisions PO prises le 2026-12-31 (ci-dessous) ; validé par l'Architecte avec les corrections de la dernière section, qui priment sur le reste du ticket (notamment l'ordre des contrôles).
- **Décisions PO du 2026-12-31 :** les sept recommandations Q1 à Q7 sont acceptées : catalogue commun au tenant ; `OWNER` et `MANAGER` ; pas de prix en C1 ; prix par défaut avec surcharge par boutique, dans la devise de l'organisation ; catégories facultatives en C3 ; unités `PIECE`, `BAG`, `BOX`, `KG`, `LITRE`, `METRE` ; SKU saisi, obligatoire, immuable, sans espace.
- **Workflow :** BA → Architecte → Développeur → Lead Developer.
- **Sources :** `product_catalog.md` (brouillon, remplacé par ce ticket là où ils divergent), `CLAUDE.md`, `conventions-store-isolation.md`, `store-isolation.md` (T11), `platform-admin-T9.md`.

## Pourquoi cette tranche

Tout le reste du catalogue (catégories, prix, offres par boutique), puis le stock et les ventes, a besoin d'une référence produit stable. C1 livre cette référence et le socle du module `catalog`, aujourd'hui vide. Elle ne dépend ni des boutiques, ni des prix, ni des catégories.

## Écarts entre le brouillon et ce qui est construit

| # | Brouillon | Réalité sur `main` | Conséquence |
|---|---|---|---|
| 1 | Rôles `TENANT_ADMIN`, `STORE_MANAGER` | `OWNER`, `MANAGER`, `STAFF`, un seul par utilisateur, en base | `TENANT_ADMIN` se lit `OWNER`. `STORE_MANAGER` n'existe pas : `MANAGER` gère **tous** les stores du tenant. §1.5, §1.6, §7, AC-10 et AC-11 sont à réécrire. |
| 2 | Permissions `PRODUCT_*`, `CATEGORY_*`, `STORE_PRODUCT_*` | Aucun système de permissions fines. L'accès est décidé par rôle et par route dans `bootstrap/security/SecurityConfiguration` | Toutes les colonnes « Permission » deviennent des rôles. Une route non listée est réservée à `OWNER`. |
| 3 | « L'affectation et les permissions sont deux concepts », droits par store | Le rôle porte sur l'utilisateur. L'appartenance ne sert qu'à choisir le store courant (`X-Store-Id`), y compris pour l'owner | Pas de droit par store. L'administration d'un store désigné (chemin) se distingue du travail dans un store (`X-Store-Id`). |
| 4 | CAT-06 « permissions Keycloak/Spring », à faire après les autres | Une première version des rôles est livrée. Keycloak authentifie seulement, seul `sub` est lu | CAT-06 disparaît : chaque tranche porte ses règles d'accès. |
| 5 | FK `store_products` vers `organization.stores` | Aucune FK entre schémas (T11-A2) | Store vérifié par un port d'annuaire propre à `catalog`. La partie SQL d'AC-05 et AC-15 sur `store_id` disparaît. |
| 6 | FK `tenant_id` vers « la table des tenants » | Pas de FK entre schémas | À supprimer. |
| 7 | Devise `XOF` seule, envoyée par le client, montants sans décimales | L'organisation choisit `XOF`, `EUR` ou `USD` à l'inscription | Contradiction à trancher avant la tranche prix (Q4). `NUMERIC(19,0)` ne convient pas à `EUR` ni `USD`. |
| 8 | Rien sur l'état du tenant | Une organisation non `ACTIVE` est refusée (`ORGANIZATION_<STATE>`) | Ajouté à C1, lectures comprises. |
| 9 | « Toute modification de prix est auditée » | Seul le journal d'audit **plateforme** existe (`organization.platform_audit_log`) | Un audit côté tenant est à construire avec la tranche prix. Il n'est pas gratuit. |
| 10 | AC-13 : mise à jour avec « version périmée » | Il existe `CONCURRENT_MODIFICATION`, mais pas de convention de version fournie par le client | À décider dans la tranche de modification (C2). |
| 11 | `PATCH` sur les produits et les prix | L'API existante utilise `POST` (actions) et `PUT`, pas `PATCH` | À aligner dans C2 et C4. |
| 12 | Commandes sans `tenantId`, résolu et contrôlé dans le handler | Le contrôleur appelle `currentTenant()` une fois et le passe dans la commande. L'accès par rôle est contrôlé dans `bootstrap` | Exemples Java du §5 à ne pas suivre. |
| 13 | `shared` contiendra « éventuellement `StoreId` » | `StoreId`, `CurrentStoreProvider` et les erreurs de store existent. `identity` porte les appartenances | Rien à créer. |
| 14 | JUnit 5, E2E React, règles ArchUnit | JUnit 6, front dans un dépôt séparé, ArchUnit reporté (T7b-0b) | Hors Definition of Done de C1. |
| 15 | CAT-07 : tests d'isolation à la fin | Les tests d'isolation sont exigés avec chaque agrégat | CAT-07 disparaît. |

`PLATFORM_ADMIN` sans accès au métier des tenants : conforme. La plateforme a son propre realm, et son jeton reçoit 401 sur les routes tenant.

## Titre

Créer et consulter les produits du catalogue d'un tenant

## Contexte / Pourquoi

Une entreprise cliente décrit une fois chacune de ses références (« Ciment 50 kg »). La même référence servira ensuite à toutes ses boutiques, chacune avec sa vente et son stock. Aujourd'hui il n'existe aucune référence produit.

## Acteur(s)

- `OWNER` et `MANAGER` : créent et consultent les produits de leur entreprise.
- `STAFF` : aucun accès dans C1.

## User stories

- En tant qu'`OWNER` ou `MANAGER`, je veux enregistrer un produit avec une référence (SKU) unique, afin que toutes mes boutiques désignent le même article de la même façon.
- En tant qu'`OWNER` ou `MANAGER`, je veux lister et consulter mes produits, afin de vérifier ce qui existe avant d'en créer un autre.

## Périmètre

- Nouveau contexte métier `catalog` avec le produit (`Product`), classé **tenant** (pas de store).
- Informations du produit : SKU, nom, description (facultative), unité, statut, date de création.
- Tout produit naît `ACTIVE`. `INACTIVE` est prévu, mais aucune action de C1 n'y conduit.
- Création, liste paginée, consultation.

## Endpoints proposés

Tous sont **tenant-scoped**. `X-Store-Id` est ignoré. Aucune requête ne porte de `tenantId` et aucune réponse ne le renvoie.

| Endpoint | Rôles | Succès | Erreurs propres |
|---|---|---|---|
| `POST /api/products` | `OWNER`, `MANAGER` | 201 `{productId, sku, name, description, unit, status, createdAt}` | 409 `PRODUCT_SKU_ALREADY_EXISTS` ; 422 `INVALID_SKU`, `INVALID_PRODUCT_NAME`, `INVALID_UNIT` |
| `GET /api/products?page=&size=` | `OWNER`, `MANAGER` | 200 `{items, page, size, totalElements}` | 400 `VALIDATION_FAILED` sur `page` ou `size` |
| `GET /api/products/{productId}` | `OWNER`, `MANAGER` | 200, même forme que la création | 404 `PRODUCT_NOT_FOUND` |

Corps de création : `{"sku": "CIMENT-50KG", "name": "Ciment 50 kg", "description": null, "unit": "BAG"}`.

Erreurs communes :

| Statut | Code | Quand |
|---|---|---|
| 401 | `TENANT_NOT_RESOLVED` | Jeton absent, invalide, inconnu, ou jeton plateforme |
| 403 | `ACCESS_DENIED` | `STAFF` |
| 400 | `VALIDATION_FAILED` | Champ obligatoire absent ou vide, longueur dépassée, corps illisible, identifiant mal formé |
| 409 | `ORGANIZATION_PENDING_VALIDATION`, `ORGANIZATION_SUSPENDED`, `ORGANIZATION_REJECTED`, `ORGANIZATION_CLOSED` | Organisation non `ACTIVE` |
| 409 | `CONCURRENT_MODIFICATION`, `DATA_INTEGRITY_VIOLATION` | Contrat commun |

**Ordre des contrôles :** authentification (401), rôle (403), format de la requête (400), puis dans le cas d'usage : état de l'organisation (409), existence (404), valeurs (422), unicité (409). L'état de l'organisation passe avant le 404 et le 422 : à valider par l'Architecte.

## Critères d'acceptation

### Création

1. **Nominal.** Given un `OWNER` d'une organisation `ACTIVE`, when il crée un produit avec SKU, nom et unité valides, then 201, le produit est `ACTIVE`, rattaché à son tenant et consultable.
2. **Manager.** Given un `MANAGER`, rattaché ou non à un store, when il crée un produit, then même résultat.
3. **Normalisation du SKU.** Given le SKU `"  ciment-50kg "`, then il est enregistré et renvoyé `CIMENT-50KG`.
4. **SKU en double.** Given `CIMENT-50KG` existe dans le tenant, when on crée `ciment-50kg`, then 409 `PRODUCT_SKU_ALREADY_EXISTS` et rien n'est créé.
5. **Même SKU chez deux tenants.** Given le tenant A a `SKU-1`, when le tenant B crée `SKU-1`, then 201, et les deux produits sont indépendants.
6. **Créations simultanées.** Given deux créations concurrentes du même SKU dans un tenant, then une seule réussit, l'autre reçoit 409 `PRODUCT_SKU_ALREADY_EXISTS`.
7. **Noms identiques.** Given deux SKU différents avec le même nom, then les deux sont acceptés.
8. **Champs manquants ou trop longs.** Given un SKU, un nom ou une unité absent ou vide, ou un champ trop long, then 400 `VALIDATION_FAILED` et rien n'est créé.
9. **Valeurs invalides.** Given un SKU au format interdit ou une unité hors liste, then 422 `INVALID_SKU` ou `INVALID_UNIT`.
10. **Description vide.** Given une description absente ou blanche, then le produit est créé sans description.
11. **Entrée appelant ignorée.** Given un corps contenant `tenantId`, `status` ou `productId`, then ces valeurs n'ont aucun effet.

### Consultation

12. **Liste.** Given des produits chez A et B, when A liste, then seuls ceux de A apparaissent, triés par SKU, avec `page`, `size`, `totalElements`.
13. **Catalogue vide ou page au-delà de la fin.** Then 200 avec `items` vide.
14. **Pagination invalide.** Given `size` à 0 ou supérieur à 100, `page` négative, ou une valeur non numérique, then 400 `VALIDATION_FAILED`, sans écho de la valeur. Par défaut : `page=0`, `size=20`.
15. **Détail.** Given un produit du tenant, then 200 avec ses informations.
16. **Produit d'un autre tenant.** Given un produit de B, when A le consulte, then 404 `PRODUCT_NOT_FOUND`, identique (hors `timestamp`) à un identifiant inconnu.

### Accès et état du tenant

17. **Non authentifié.** Then 401 `TENANT_NOT_RESOLVED`, rien n'est lu ni écrit.
18. **`STAFF`.** Given un `STAFF`, when il appelle l'un des trois endpoints, then 403 `ACCESS_DENIED`.
19. **Organisation non active.** Given une organisation `PENDING_ACTIVATION`, `SUSPENDED`, `REJECTED` ou `CLOSED`, when un `OWNER` crée, liste ou consulte, then 409 avec le code de l'état, et rien n'est écrit.
20. **Réactivation.** Given une organisation suspendue puis réintégrée, then le catalogue est de nouveau accessible, inchangé.

## Règles métier

- Un produit appartient à un seul tenant, pour toujours.
- Le catalogue est commun à toutes les boutiques du tenant. Créer un produit ne le met en vente dans aucune boutique et ne crée aucun stock.
- Le SKU est obligatoire, saisi par l'utilisateur, normalisé (espaces de bord retirés, majuscules indépendantes de la langue du serveur), puis comparé.
- Format proposé du SKU : 1 à 80 caractères parmi lettres A-Z, chiffres, `-`, `_`, `.`, `/`, commençant par une lettre ou un chiffre, sans espace.
- Le SKU est unique par tenant, produits inactifs compris. Il n'est jamais réattribué.
- Le SKU est immuable.
- Le nom est obligatoire, 200 caractères au plus, et n'a pas à être unique.
- La description est facultative, 2000 caractères au plus.
- L'unité est obligatoire, choisie dans la liste : `PIECE`, `BAG`, `BOX`, `KG`, `LITRE`, `METRE` (liste à confirmer, Q6).
- Aucun produit n'est supprimé physiquement.
- Le catalogue n'est accessible que pour une organisation `ACTIVE`.
- La création d'un produit est un fait métier que les autres contextes pourront consommer (`ProductCreated`, avec le tenant).

## Hors périmètre

- Modification, désactivation, réactivation, recherche et filtres (C2).
- Catégories (C3).
- Prix et devise (C4, C6).
- Offres par boutique et tout accès `STAFF` (C5, C7).
- Stock, ventes, coût d'achat.
- Variantes, services, code-barres, images, import en masse.
- Suppression physique, audit côté tenant.
- Écrans front (dépôt `quine-erp-front`).

## Definition of Done

- Tests unitaires du produit et des cas d'usage ; tests web pour les codes et l'ordre des contrôles.
- Test d'intégration PostgreSQL : unicité du SKU par tenant, créations concurrentes, isolation entre deux tenants. Le test cross-store n'est pas requis (agrégat tenant).
- Module câblé dans `bootstrap` (configuration, persistance, migrations dans son propre schéma `catalog`, routes et rôles).
- Garde des contraintes de DTO, collection Postman et `CLAUDE.md` à jour.

## Points laissés à l'Architecte

- **État de l'organisation :** `catalog` ne dépend pas d'`organization`. Aujourd'hui seul `identity` a son port (`TenantActivity`), branché dans `bootstrap`. La garde partagée dans `shared` envisagée par T9 (A-5) n'a pas été construite. Port propre à `catalog` ou garde partagée ?
- **Pagination :** l'exception des paramètres de requête invalides vit dans `organization`. La partager dans `web-shared` ou créer celle de `catalog` ? Les messages doivent être fixes.
- **Socle :** le module n'a aucune dépendance et son unique classe est dans `com.zim.quine`, pas `com.zim.catalog`.
- **Stores (C5) :** l'offre boutique sera le premier agrégat porteur d'un `StoreId` dans `catalog`. Vérifier l'effet sur la règle ArchUnit prévue par T11-A5.

## Découpage du reste

| Tranche | Contenu | Dépend de | Accès proposé |
|---|---|---|---|
| **C2** | Modifier nom, description (unité selon PO) ; désactiver et réactiver ; recherche par SKU ou nom ; filtre par statut | C1 | `OWNER`, `MANAGER` |
| **C3** | Catégories : créer, lister, renommer, désactiver ; classer un produit ; filtrer par catégorie | C1 (C2 pour reclasser) | `OWNER`, `MANAGER` |
| **C4** | Prix de vente par défaut dans la devise de l'organisation, et journal des changements de prix | C2 | À trancher |
| **C5** | Activer ou désactiver un produit dans une boutique désignée (`PUT /api/stores/{storeId}/products/{productId}`) | C2 | `OWNER`, `MANAGER` |
| **C6** | Prix propre à une boutique, retour au prix par défaut, prix effectif et sa source | C4, C5 | Comme C4 |
| **C7** | Consulter les produits en vente dans son store courant (**store-scoped**, `X-Store-Id`) | C5 (C6 pour le prix) | `OWNER`, `MANAGER`, `STAFF` |

Ordre recommandé : C1 → C2 → C4 → C5 → C6 → C7. C3 peut se faire à tout moment après C2. `inventory` peut commencer après C1 (et C5 si le stock exige une offre active).

À retenir pour C5 et au-delà :
- Le `storeId` du chemin désigne une cible d'administration, vérifiée par un annuaire. Un store inconnu, inactif ou d'un autre tenant donne 404 `STORE_NOT_FOUND`.
- Sans offre, un produit n'est **pas** en vente dans la boutique.
- L'offre est une donnée de store : lecture et écriture filtrées par tenant et store, avec test cross-store obligatoire.

## Questions au product owner

### À trancher avant de démarrer C1 ou de figer le modèle

**Q1. Le catalogue est-il commun à toutes les boutiques d'une entreprise ?** (T11 Q6, jamais confirmée.)
- **A (recommandée)** : commun au tenant. Chaque boutique choisira ce qu'elle vend et à quel prix.
- B : un catalogue par boutique. Cela change tout le modèle et C1.

**Q2. Qui crée et consulte les produits ?**
- **A (recommandée)** : `OWNER` et `MANAGER`. Le `MANAGER` gère déjà tous les stores.
- B : `OWNER` écrit, `MANAGER` consulte.

Dans les deux cas, `STAFF` n'aura accès qu'à l'offre de sa boutique (C7).

**Q3. Le prix fait-il partie de la création d'un produit ?**
- **A (recommandée)** : non, il arrive en C4. Il sera facultatif sur le produit, et un produit sans prix n'est pas vendable.
- B : prix par défaut obligatoire dès C1. C1 doit alors traiter devise, montants et droits sur les prix.

**Q4. Quel modèle de prix et quelle devise ?**
- **A (recommandée)** : prix par défaut sur le produit, surcharge facultative par boutique, dans la devise de l'organisation (`XOF`, `EUR` ou `USD`), avec les décimales de cette devise.
- B : prix uniquement par boutique, sans prix par défaut.
- C : `XOF` imposé. Il faut alors décider du sort des organisations en `EUR` ou `USD`.

**Q5. Les catégories ?**
- **A (recommandée)** : facultatives, une seule par produit, sans hiérarchie, livrées en C3.
- B : obligatoires. Les catégories passent alors avant les produits.
- C : hiérarchiques ou multiples.

**Q6. Quelle unité de mesure ?** Elle conditionnera les quantités de stock et de vente.
- **A (recommandée)** : liste fermée fournie par la plateforme. Merci de la confirmer ou de la compléter.
- B : texte libre.
- C : liste gérée par chaque entreprise (tranche supplémentaire).

**Q7. Comment le SKU est-il défini ?**
- **A (recommandée)** : saisi, obligatoire, immuable, au format ci-dessus. Vos références actuelles contiennent-elles des espaces ou d'autres caractères ?
- B : généré automatiquement.
- C : facultatif.

### Peuvent attendre

| Sujet | Avant | Recommandation |
|---|---|---|
| Variantes (taille, couleur) et services sans stock | `inventory` | Chaque variante est un produit ; distinction bien/service ajoutée avant le stock |
| Unité modifiable après création | C2 | Non dès qu'un stock ou une vente existe |
| Produit inactif réactivable | C2 | Oui |
| Deux personnes modifient le même produit | C2 | Refuser la seconde modification |
| Qui change les prix, et trace obligatoire | C4 | `OWNER` seul au départ ; trace obligatoire (auteur, date, ancien et nouveau montant, store) |
| Prix à zéro | C4 | Refusé |
| Une nouvelle boutique reçoit-elle tout le catalogue | C5 | Non |
| `STAFF` voit-il les prix d'autres boutiques | C7 | Non, jamais |
| Lecture du catalogue d'une organisation close | Avant production | Refusée, comme le reste |
| Code-barres, import en masse | Plus tard | Tickets séparés |
| Prix de vente sous le prix d'achat | Modélisation des achats | Ne pas bloquer le catalogue |

La question du brouillon sur les clients et fournisseurs relève des modules `customer` et `supplier`, pas du catalogue.

## Validation Architecte (2026-12-31)

**Verdict :** conception validée avec les corrections du §1. Les décisions PO Q1 à Q7 ne sont pas rouvertes. Vérifié par lecture du code de la branche courante (égale à `main`), sans build.

### 1. Corrections au ticket

| # | Point du ticket | Correction |
|---|---|---|
| K1 | « Ordre des contrôles » : état de l'organisation avant 404 et 422 | **Non retenu.** `CLAUDE.md`, T9 et `identity` (`CreateUserHandler`, `AttachUserToStoreHandler`) appliquent 404, puis 422, puis 409. Ordre de C1 : 401, 403, 400, puis dans le handler 404, 422, état de l'organisation (409), unicité (409). L'état est la **première règle métier**. AC-19 reste vrai pour une requête valide : un produit inexistant donne 404 et une valeur invalide donne 422, quel que soit l'état. Rien n'est écrit dans aucun cas. |
| K2 | 422 `INVALID_SKU`, `INVALID_PRODUCT_NAME`, `INVALID_UNIT` | Ajouter 422 `INVALID_PRODUCT_DESCRIPTION`. Une description contenant un caractère de contrôle (notamment NUL, que PostgreSQL refuse) doit avoir une réponse propre. |
| K3 | AC-3 et AC-8 : longueurs | La longueur est contrôlée par le DTO sur la valeur **brute**, avant retrait des espaces. Un SKU de plus de 80 caractères bruts donne 400, même si la valeur nettoyée tiendrait. |
| K4 | AC-14 | Ajouter une borne haute : `page` entre 0 et 1 000 000, comme sur la route plateforme. |
| K5 | AC-16 | Le message de `PRODUCT_NOT_FOUND` est fixe (`Product not found`) et ne contient pas l'identifiant, sinon les deux réponses diffèrent. |

### 2. Décisions sur les points laissés à l'Architecte

- **A1, état de l'organisation : port propre à `catalog`.** `com.zim.catalog.application.port.TenantActivity` (`void requireActive(TenantId)`), branché dans `bootstrap`. Pas de garde dans `shared` : ce serait un second mécanisme à côté de celui d'`identity`.
  - Dans `organization`, `CheckTenantCanManageUsersHandler` devient `CheckTenantIsActiveHandler` et `OrganizationMustBeActiveToManageUsersRule` devient `OrganizationMustBeActiveRule`, avec le message `The organization is not active`. Sans cela, `catalog` renverrait « Users can only be managed... ».
  - Les codes ne changent pas. Adapter `OrganizationConfiguration` et `bootstrap/.../store/OrganizationTenantActivity`. Aucun test ne référence ces noms.
- **A2, pagination : partage dans `web-shared`, sans copie.**
  - Déplacer `InvalidQueryParameterException` vers `com.zim.shared.web`.
  - Déplacer son handler (400 `VALIDATION_FAILED`) de `ApiExceptionHandler` vers `GenericExceptionAdvice`. Il ne doit rester qu'un seul mapping (`AdviceAssertions`).
  - Créer `com.zim.shared.web.QueryParameters.integer(String name, String value, int min, int max)` à partir de la méthode privée de `PlatformOrganizationController`, qui l'utilise ensuite.
  - Messages fixes : `page: must be between 0 and 1000000`, `size: must be between 1 and 100`.
- **A3, socle.** Supprimer `com/zim/quine/Main.java` de `catalog` (`bootstrap` a une classe de même nom). Paquet racine `com.zim.catalog`.
- **A4, stores (C5).** Aucun effet sur C1. T11-A5 reste valable. En C5, `catalog` devient mixte : la future règle ArchUnit doit donc s'appliquer **par agrégat** et non par module. `StoreProduct` imposera `(TenantId, StoreId)` à chaque méthode de son repository, un port d'annuaire propre à `catalog` et le test cross-store.

### 3. Modèle de domaine (`com.zim.catalog.domain`)

| Type | Contenu |
|---|---|
| `model.Product extends AggregateRoot` | `ProductId id`, `TenantId tenantId`, `Sku sku`, `ProductName name`, `ProductDescription description` (nullable), `UnitOfMeasure unit`, `ProductStatus status`, `Instant createdAt`. `static create(..., UUID eventId, Instant createdAt)` donne `ACTIVE` et enregistre `ProductCreated`. `static reconstitute(...)` n'enregistre rien. |
| `model.ProductStatus` | `ACTIVE`, `INACTIVE` |
| `valueobject.ProductId` | record `(UUID value)` |
| `valueobject.Sku` | record `(String value)` |
| `valueobject.ProductName` | record `(String value)` |
| `valueobject.ProductDescription` | record `(String value)`, plus `static ofNullable(String)` qui renvoie `null` si l'entrée est nulle ou blanche |
| `valueobject.UnitOfMeasure` | enum `PIECE, BAG, BOX, KG, LITRE, METRE`, plus `static parse(String)` en correspondance **exacte** (`bag` est refusé), sinon `INVALID_UNIT` |
| `event.ProductCreated implements DomainEvent` | `eventId, productId, tenantId, sku, unit, occurredAt`. `TYPE = "catalog.product-created.v1"` |
| `rule.ProductSkuMustBeUniqueRule` | record `(boolean alreadyExists)`, code `PRODUCT_SKU_ALREADY_EXISTS` |
| `repository.ProductRepository` | `void add(Product)`, `Optional<Product> findById(TenantId, ProductId)`, `boolean existsBySku(TenantId, Sku)` |
| `exception.InvalidValueException extends DomainException` | même forme que dans `organization` |

Validation des value objects (toute valeur refusée lève `InvalidValueException`, donc 422) :

- **`Sku`** : `strip()`, puis contrôle de `^[A-Za-z0-9][A-Za-z0-9._/-]{0,79}$`, **puis** `toUpperCase(Locale.ROOT)`. L'ordre compte : mis en majuscules d'abord, `ß`, `ı` ou `ﬁ` deviendraient des lettres ASCII et seraient acceptés. Ne pas utiliser le drapeau `UNICODE_CASE`.
- **`ProductName`** : `strip()`, non vide, 200 caractères au plus, aucun caractère de contrôle ISO.
- **`ProductDescription`** : `strip()`, 2000 caractères au plus, aucun caractère de contrôle sauf `\n`, `\r` et `\t`.

Le domaine reste sans dépendance à un framework.

### 4. Couche application (`com.zim.catalog.application`)

| Paquet | Classes |
|---|---|
| `command` | `CreateProductCommand(TenantId tenantId, String sku, String name, String description, String unit)` |
| `query` | `GetProductQuery(TenantId, UUID productId)`, `ListProductsQuery(TenantId, int page, int size)` |
| `handler` | `CreateProductHandler`, `GetProductHandler`, `ListProductsHandler`. Méthode `handle` dans les trois. |
| `port` | `TenantActivity`, `ProductReader` (`ProductPage findPage(TenantId, int page, int size)`), `ProductIdGenerator`, `EventIdGenerator`, `ClockProvider`, `DomainEventPublisher` |
| `result` | `ProductResult(productId, sku, name, description, unit, status, createdAt)`, `ProductPage(List<ProductResult> items, int page, int size, long totalElements)` |
| `exception` | `ProductNotFoundException` (message fixe) |

Déroulé :

- **`CreateProductHandler`** :
  1. Construire les value objects dans l'ordre `sku`, `name`, `description`, `unit` (422).
  2. `tenantActivity.requireActive(tenantId)` (409).
  3. `ProductSkuMustBeUniqueRule` avec `existsBySku` (409).
  4. `Product.create`, puis `repository.add`, puis `publish(product.pullDomainEvents())`.
- **`GetProductHandler`** : `findById(tenantId, id)`, sinon 404. Puis `requireActive`. Puis le résultat.
- **`ListProductsHandler`** : `requireActive`, puis `findPage`.

Les trois handlers sont transactionnels, lectures comprises.

### 5. Infrastructure (`com.zim.catalog.infrastructure`)

**Migration** `catalog/src/main/resources/db/migration/catalog/V1__create_catalog_schema.sql` :

```sql
CREATE SCHEMA IF NOT EXISTS catalog;

CREATE TABLE catalog.products (
  id          UUID          NOT NULL,
  tenant_id   UUID          NOT NULL,
  sku         VARCHAR(80)   COLLATE "C" NOT NULL,
  name        VARCHAR(200)  NOT NULL,
  description VARCHAR(2000),
  unit        VARCHAR(10)   NOT NULL,
  status      VARCHAR(10)   NOT NULL,
  created_at  TIMESTAMPTZ   NOT NULL,
  version     BIGINT        NOT NULL,
  CONSTRAINT pk_products PRIMARY KEY (id),
  CONSTRAINT uk_products_tenant_sku UNIQUE (tenant_id, sku),
  CONSTRAINT ck_products_sku_format CHECK (sku ~ '^[A-Z0-9][A-Z0-9._/-]{0,79}$'),
  CONSTRAINT ck_products_name_not_blank CHECK (btrim(name) <> ''),
  CONSTRAINT ck_products_description_not_blank CHECK (description IS NULL OR btrim(description) <> ''),
  CONSTRAINT ck_products_unit CHECK (unit IN ('PIECE','BAG','BOX','KG','LITRE','METRE')),
  CONSTRAINT ck_products_status CHECK (status IN ('ACTIVE','INACTIVE'))
);
```

- Aucune FK vers un autre schéma.
- `uk_products_tenant_sku` sert l'unicité, la recherche et le tri. Aucun autre index n'est nécessaire.
- `COLLATE "C"` rend le tri par SKU déterministe. La collation par défaut ignorerait en partie la ponctuation.
- `version` prépare C2.

**Persistance :**

- `persistence.entity.ProductEntity` : `@Table(name = "products", schema = "catalog")`, avec `@Version Long version`. La version nulle fait que `saveAndFlush` insère au lieu de fusionner. L'agrégat ne porte pas la version en C1.
- `persistence.mapper.ProductPersistenceMapper`.
- `persistence.repository.SpringDataProductRepository extends JpaRepository<ProductEntity, UUID>` : `findByIdAndTenantId`, `existsByTenantIdAndSku`, `findByTenantId(UUID, Pageable)`. N'utiliser que ces lectures filtrées par tenant.
- `persistence.adapteur.ProductRepositoryAdapter` et `ProductReaderAdapter` (`PageRequest.of(page, size, Sort.by("sku"))`).

**Créations concurrentes (AC-6).** `add` fait `saveAndFlush`. Il intercepte `DataIntegrityViolationException`, et **seulement** si la contrainte violée est `uk_products_tenant_sku` (même méthode `violates` que `OrganizationRepositoryAdapter`), lève `new BusinessRuleViolationException(new ProductSkuMustBeUniqueRule(true))`. Toute autre violation remonte en `DATA_INTEGRITY_VIOLATION`. La pré-vérification `existsBySku` ne remplace pas la contrainte.

**`event.SpringDomainEventPublisher`** : implémente le port de `catalog`.

**`configuration.CatalogConfiguration`** :

- Déclare les adaptateurs, les générateurs et les handlers, enveloppés avec la même méthode `transactional(...)` que `organization`.
- `ListProductsHandler` utilise une transaction en lecture seule `REPEATABLE_READ`, pour que la page et le total soient cohérents.
- Noms de beans préfixés pour éviter les collisions avec `organization` : `catalogClockProvider`, `catalogEventIdGenerator`, `catalogDomainEventPublisher`.
- L'horloge renvoie `Instant.now().truncatedTo(ChronoUnit.MICROS)`, pour que `createdAt` soit identique à la création et à la relecture.
- Aucune implémentation par défaut de `TenantActivity`.

### 6. Présentation (`com.zim.catalog.presentation.rest`)

`ProductController`, `@RequestMapping("/api/products")`, tenant-scoped. Il appelle `currentTenant()` une fois et ne lit jamais `X-Store-Id`.

- `POST` : corps `@Valid @RequestBody`, réponse 201 `ProductResponse`, sans en-tête `Location`.
- `GET` : `page` et `size` reçus en `String` (défauts `"0"` et `"20"`), convertis par `QueryParameters.integer`. Réponse `ProductListResponse(items, page, size, totalElements)`.
- `GET /{productId}` : `@PathVariable("productId") UUID`. Un identifiant mal formé donne déjà 400 par l'advice générique.

`request.CreateProductRequest` n'utilise que des contraintes à texte figé :

```java
@NotBlank @Size(max = 80)   String sku,
@NotBlank @Size(max = 200)  String name,
@Size(max = 2000)           String description,
@NotBlank                   String unit
```

- `unit` reste une `String`, pour qu'une valeur inconnue donne 422 et non 400.
- `tenantId`, `status` et `productId` envoyés dans le corps sont ignorés (AC-11, à tester).

`response.ProductResponse(productId, sku, name, description, unit, status, createdAt)` : la même forme pour la création, le détail et les éléments de la liste. `description` vaut `null` quand elle est absente.

`exception.CatalogApiExceptionHandler` : `@RestControllerAdvice(basePackageClasses = ProductController.class)`, `@Order(AdviceOrder.MODULE)`. Il ne traite que `ProductNotFoundException` (404 `PRODUCT_NOT_FOUND`).

### 7. Maven et `bootstrap`

**`catalog/pom.xml`** :

- Dépendances : les mêmes que `organization/pom.xml` (`shared`, `web-shared`, web, validation, data-jpa, postgresql, flyway, puis les dépendances de test dont le test-jar de `web-shared`).
- Enforcer `bannedDependencies` : exclure `organization` et `identity`.
- Ajouter `catalog` aux exclusions des poms d'`organization` et d'`identity`.

**`bootstrap`** :

- `pom.xml` : dépendance `catalog`.
- `QuineApplication` :
  - `@Import` de `CatalogConfiguration`, `ProductController` et `CatalogApiExceptionHandler` ;
  - `@EntityScan` sur `com.zim.catalog.infrastructure.persistence.entity` ;
  - `@EnableJpaRepositories` sur `com.zim.catalog.infrastructure.persistence.repository`.
- `FlywayConfiguration` : `catalogFlyway` et `catalogFlywayInitializer`.
- Nouveau `com.zim.quine.catalog.CatalogTenantActivity` (`@Component`) : implémente le port de `catalog` en appelant `CheckTenantIsActiveHandler`.
- `SecurityConfiguration`, chaîne tenant, avant `anyRequest()` :

```java
.requestMatchers(HttpMethod.GET, "/api/products", "/api/products/*")
.hasAnyRole(OWNER, MANAGER)
.requestMatchers(HttpMethod.POST, "/api/products")
.hasAnyRole(OWNER, MANAGER)
```

Aucun changement dans `Dockerfile` (`COPY . .` et `-pl bootstrap -am` embarquent le module), `docker-compose.yml` ou `application.yaml`. La base de développement n'a pas besoin d'être réinitialisée.

### 8. Multi-tenancy

- `Product` porte un `TenantId` et toutes les lectures le prennent en paramètre.
- Le produit d'un autre tenant est indiscernable d'un produit absent.
- L'unicité du SKU est limitée au tenant.
- L'agrégat est classé **tenant** et les trois routes **tenant-scoped**. Le test cross-store n'est pas requis.

### 9. Tests

| Couche | Tests |
|---|---|
| Domaine | `ProductTest` (naît `ACTIVE`, un événement, rien à la reconstitution). `SkuTest` (AC-3, limites 1, 80 et 81, `ß` et `ı` refusés, locale par défaut `tr`). `ProductNameTest`, `ProductDescriptionTest`, `UnitOfMeasureTest`, `ProductSkuMustBeUniqueRuleTest`. |
| Application | Un test par handler avec doublures en mémoire : ordre 404, 422, 409, rien d'écrit ni publié en cas de refus, isolation entre deux tenants. |
| Web (`ProductControllerTest`) | Imports : contrôleur, `CatalogApiExceptionHandler`, `WebSharedConfiguration`. Cas : 201 et forme exacte, champs ignorés, 400 (manquants, trop longs, corps illisible, UUID mal formé, `page` et `size` invalides sans écho), 401, 404, 409, 422. |
| Garde | `catalog/.../presentation/rest/request/RequestDtoConstraintGuardTest` |
| `catalog`, PostgreSQL | `ProductRepositoryAdapterIT` (tri, pagination, page au-delà de la fin, isolation). `ProductDatabaseConstraintsIT` (unicité par tenant, même SKU chez deux tenants, contraintes `CHECK`). `ProductConcurrencyIT` (handler réel, plusieurs tours, un seul succès et un seul `PRODUCT_SKU_ALREADY_EXISTS`, `@Transactional(propagation = NOT_SUPPORTED)`, `TenantActivity` de test). |
| Supports de test | `CatalogTestApplication`, `CatalogJpaTestApplication`, `PostgresIntegrationTest`, `application-test.yaml` (schéma `catalog`), sur le modèle d'`organization`. |
| `web-shared` | 400 de `InvalidQueryParameterException` dans `GenericExceptionAdviceTest`, `QueryParametersTest`. Les tests plateforme d'`organization` doivent rester verts sans changement de réponse. |
| `bootstrap` | `QuineApplicationIT` : table `products` et son historique Flyway dans le schéma `catalog`. `AuthenticationEndToEndIT` : `OWNER` et `MANAGER` en 201 et 200, `STAFF` en 403 sur les trois routes, organisation en attente, suspendue puis réintégrée (AC-19, AC-20), deux tenants. `AdviceMappingTest` et le contrôle « 401 sur toute route » couvrent les nouveautés sans modification. |

Les classes `*IT` doivent être lancées explicitement avec `-Dtest=...` (Docker requis).

### 10. Documentation

- `docs/postman` : un dossier « Catalog » (nominal, doublon, mêmes SKU chez A et B, `STAFF` en 403, organisation non active, pagination invalide), sans identifiants secrets.
- `CLAUDE.md` :
  - `catalog` n'est plus un module vide, et il est câblé dans `bootstrap` ;
  - `InvalidQueryParameterException` et `QueryParameters` vivent dans `web-shared` ;
  - `catalog` ne dépend ni d'`organization` ni d'`identity`.

### 11. Risques et compromis

- Une suspension validée entre le contrôle d'état et l'insertion laisse passer la création. Ce risque est accepté, comme dans `identity`.
- Un tenant sans organisation (données incohérentes) donne 500, comme aujourd'hui.
- `ProductCreated` est publié sans outbox et n'a aucun consommateur. Un futur module ne pourra pas importer la classe de `catalog` : le contrat intermodule reste à définir avec le premier consommateur.
- `transactional(...)` et le publisher d'événements sont dupliqués une fois de plus. Leur mutualisation relève d'un ticket séparé.

### 12. Questions ouvertes

Aucune ne bloque le développement. K2 ajoute un code au contrat, à porter à la connaissance du PO et du front.
