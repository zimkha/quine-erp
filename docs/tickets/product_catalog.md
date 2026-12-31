# 1. Objectif et vocabulaire

Un **tenant** représente une entreprise cliente. Une entreprise possède une organisation et peut gérer plusieurs **stores** (boutiques). Un **Product** est une référence du catalogue **du tenant**, pas d'une boutique. Le même produit peut être vendu dans plusieurs boutiques, chacune avec son propre prix et, ultérieurement, son propre stock.

Exemple : le tenant A crée une seule référence `CIMENT-50KG`. Les boutiques Dakar et Thiès peuvent l'activer et lui attribuer respectivement 4 000 et 4 200 XOF. Le tenant B peut avoir une référence portant le même SKU sans partager aucune donnée avec A.

### Principes non négociables

1. Le catalogue est **tenant-scoped** ; les opérations de stock et de vente seront **store-scoped**.
2. Le `tenantId` est obtenu à partir du contexte d'identité validé côté serveur, jamais accepté comme autorité depuis un DTO, un chemin ou un en-tête utilisateur.
3. Un produit n'appartient qu'à un tenant et n'est jamais transféré d'un tenant à l'autre.
4. Une boutique ne peut référencer qu'un produit de son tenant.
5. Le `TENANT_ADMIN` peut gérer le catalogue et les prix de toutes les boutiques **de son tenant**, sans être limité au store actuellement sélectionné ; ce pouvoir doit être explicitement autorisé.
6. Un `STORE_MANAGER` n'a pas, par défaut, le droit de créer des produits ni de changer les prix.
7. L'existence d'un produit ou d'une boutique d'un autre tenant ne doit pas être révélée par l'API.
8. Les prix historiques des ventes futures seront figés sur les lignes de vente ; changer un prix catalogue ne modifiera jamais une vente passée.

## 2. Frontières des modules DDD

| Module | Agrégats / responsabilités | Scope |
|---|---|---|
| `organization` | `Organization`, `Store`, cycle de vie des boutiques | Tenant |
| `catalog` | `Product`, `Category`, `StoreProduct` (offre locale / prix) | Tenant, avec référence au store |
| `inventory` (ultérieur) | `Stock`, `StockMovement`, réservations | Tenant + Store |
| `sales` (ultérieur) | `Sale`, `SaleLine`, prix effectivement facturé | Tenant + Store |
| `identity` | Identité, rattachement utilisateur-store | Tenant + Store |
| `shared` | `TenantId`, éventuellement `StoreId`, types transverses stables | Technique |

**Choix DDD :** `Product` et `StoreProduct` sont deux agrégats distincts : changer le prix d'une boutique ne doit pas verrouiller ou modifier l'agrégat `Product`. `StoreProduct` désigne l'offre d'un produit dans une boutique ; le stock est un autre agrégat, dans `inventory`. Éviter un objet `Product` contenant une collection JPA de toutes les boutiques et tous les stocks.

### Modèle conceptuel

```text
Tenant (1) ─── (1) Organization ─── (N) Store
   │                                    │
   ├── (N) Category                     │
   ├── (N) Product ─── (0..N) StoreProduct ── (1) Store
   │                       │
   │                       └── prix de vente local, statut de commercialisation
   └── (N) Users / permissions

Plus tard : InventoryStock = (tenantId, storeId, productId, quantity)
```

## 3. Règles métier détaillées

### CAT-01 — Création de produit

- Seul un acteur disposant de `PRODUCT_CREATE` dans le tenant courant peut créer un produit.
- Champs MVP : `id`, `tenantId`, `sku`, `name`, `categoryId` (optionnel selon politique), `unit`, `defaultSalePrice`, `currency`, `status`, `createdAt`, `updatedAt`, `version`.
- Le SKU est unique **par tenant**, après normalisation définie (ex. trim + majuscules avec `Locale.ROOT`). Il peut être identique dans deux tenants différents.
- Le nom est obligatoire et limité en longueur ; deux produits peuvent partager un nom, mais pas le même SKU dans un tenant.
- `defaultSalePrice >= 0` ; les montants sont stockés en `NUMERIC`, jamais en `float`/`double`. Pour le MVP Sénégal : `XOF`, sans décimales dans les montants soumis à l'API ; prévoir une représentation monétaire extensible.
- Une catégorie renseignée doit appartenir au même tenant et être active, si cette politique est retenue.
- La création d'un produit **ne crée pas automatiquement de stock**. Par défaut, il n'est pas commercialisé dans une boutique tant qu'une offre `StoreProduct` n'y est pas créée.

### CAT-02 — Modification de produit

- `PRODUCT_UPDATE` requis. Modification possible du nom, de la description, de l'unité et du prix par défaut selon la politique métier.
- `tenantId` et `id` immuables. **Recommandation MVP : SKU immuable après création** pour éviter les ruptures de référencement ; si modification requise, prévoir un cas d'usage explicite et un audit.
- Utiliser un contrôle de concurrence optimiste (`version`) pour éviter les écrasements silencieux.
- Une modification du prix par défaut n'affecte que les boutiques qui n'ont **pas** de prix spécifique.

### CAT-03 — Catégories

- Une catégorie est propre à un tenant ; `categoryId` d'un autre tenant est traité comme inexistant.
- Unicité recommandée de `code` par tenant. Pas de suppression physique d'une catégorie utilisée par des produits.
- Décision à valider : catégorie obligatoire ou facultative à la création d'un produit.

### CAT-04 — Activation d'un produit dans une boutique

- L'admin choisit une boutique du même tenant et y crée une offre `StoreProduct` (`tenantId`, `storeId`, `productId`, `active`, `salePriceOverride`, `version`).
- Une seule offre par `(tenantId, storeId, productId)` ; la base garantit cette unicité.
- Le store doit être actif et le produit commercialisable. Une offre inactive n'est pas vendable.
- L'absence d'offre signifie **non commercialisé dans cette boutique**, et non « prix par défaut automatiquement applicable partout ».
- L'offre n'est pas un stock : une boutique peut avoir un produit activé avec quantité zéro.

### CAT-05 — Prix par boutique

- `salePriceOverride` est nullable : `null` = utiliser le `defaultSalePrice` du produit ; valeur `0` = prix explicite de zéro (si autorisé par la politique de vente).
- Prix effectif = `COALESCE(store_product.sale_price_override, product.default_sale_price)` **uniquement si l'offre est active et le produit actif**.
- Seul `PRODUCT_PRICE_UPDATE` autorise la modification de `salePriceOverride` ou du prix par défaut.
- L'API de prix doit vérifier l'appartenance au tenant de **la boutique et du produit** ; le `storeId` du chemin désigne ici une **ressource cible d'administration**, pas nécessairement le store sélectionné pour une vente.
- Toute modification de prix est auditée : auteur, date, ancien montant, nouveau montant, tenant, boutique ou `DEFAULT`.
- Ne pas recalculer les prix des ventes passées ; le module `sales` persistera `unitPrice`, `currency`, remise et total au moment de la transaction.

### CAT-06 — Désactivation et suppression

- Préférer une désactivation (`INACTIVE`) plutôt qu'une suppression physique après utilisation métier.
- Un produit inactif n'est plus vendable, même si son offre locale est active. Les stocks et l'historique des ventes restent conservés.
- Une boutique désactivée ne peut pas vendre, même si ses offres sont actives.
- La suppression physique n'est autorisée que pour une donnée jamais référencée, avec règle explicite et vérification transactionnelle ; sinon refuser ou désactiver.

### CAT-07 — Isolation et autorisation

- Toute lecture ou mutation du catalogue filtre par `tenantId` serveur. `findById(productId)` seul est interdit dans les adaptateurs exposant des cas d'usage métier.
- Les opérations `StoreProduct` filtrent `tenantId`, `storeId`, `productId`.
- Pour une ressource d'un autre tenant, retourner le même `404` et le même code métier que pour une ressource absente. Les droits manquants sur une ressource autorisée peuvent donner `403` après authentification.
- Une requête tenant-scoped d'administration ne doit **pas** être limitée arbitrairement au store de session ; le `TENANT_ADMIN` peut cibler les stores de son tenant selon ses permissions.
- La validation de l'identité via Keycloak ne remplace jamais les contrôles d'appartenance et de permissions en PostgreSQL.

## 4. Schéma PostgreSQL proposé

> SQL illustratif : adapter les noms de schémas, conventions Flyway et contraintes à la base existante. La migration est à tester avec Testcontainers sur une base représentative. Les clés composites supposent `organization.stores(id, tenant_id)` unique.

```sql
CREATE SCHEMA IF NOT EXISTS catalog;

CREATE TABLE catalog.categories (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(160) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_category_tenant_code UNIQUE (tenant_id, code),
    CONSTRAINT uq_category_id_tenant UNIQUE (id, tenant_id)
);

CREATE TABLE catalog.products (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    category_id UUID NULL,
    sku VARCHAR(80) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    unit VARCHAR(24) NOT NULL,
    default_sale_price NUMERIC(19, 0) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'XOF',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_product_price CHECK (default_sale_price >= 0),
    CONSTRAINT ck_product_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT uq_product_tenant_sku UNIQUE (tenant_id, sku),
    CONSTRAINT uq_product_id_tenant UNIQUE (id, tenant_id),
    CONSTRAINT fk_product_category_tenant FOREIGN KEY (category_id, tenant_id)
      REFERENCES catalog.categories (id, tenant_id)
);

CREATE TABLE catalog.store_products (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    store_id UUID NOT NULL,
    product_id UUID NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    sale_price_override NUMERIC(19, 0),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_store_product_price CHECK (sale_price_override IS NULL OR sale_price_override >= 0),
    CONSTRAINT uq_store_product UNIQUE (tenant_id, store_id, product_id),
    CONSTRAINT fk_store_product_store_tenant FOREIGN KEY (store_id, tenant_id)
      REFERENCES organization.stores (id, tenant_id),
    CONSTRAINT fk_store_product_product_tenant FOREIGN KEY (product_id, tenant_id)
      REFERENCES catalog.products (id, tenant_id)
);

CREATE INDEX idx_products_tenant_status ON catalog.products (tenant_id, status);
CREATE INDEX idx_store_products_tenant_store ON catalog.store_products (tenant_id, store_id);
```

**Points de vigilance :** ajouter si nécessaire une FK `tenant_id` vers la table des tenants pour `products` et `categories`, selon les conventions de modules retenues. L'unicité du SKU dépend de la normalisation : normaliser côté domaine **et** assurer la cohérence de la contrainte SQL (collation / index fonctionnel si besoin). La FK composite de catégorie avec `category_id` nullable est inactive lorsque `category_id IS NULL`, ce qui est voulu.

## 5. Ports et cas d'usage (Java)

```java
public record CreateProductCommand(
        String sku,
        String name,
        UUID categoryId,
        String unit,
        BigDecimal defaultSalePrice,
        String currency
) {}

public record SetStorePriceCommand(
        UUID storeId,
        UUID productId,
        BigDecimal priceOverride // null = retour au prix par défaut
) {}

public interface ProductRepository {
    Optional<Product> findById(TenantId tenantId, ProductId productId);
    boolean existsBySku(TenantId tenantId, String normalizedSku);
    Product save(Product product);
}

public interface StoreProductRepository {
    Optional<StoreProduct> findByStoreAndProduct(
        TenantId tenantId, StoreId storeId, ProductId productId);
    StoreProduct save(StoreProduct storeProduct);
}
```

Ces exemples sont des **contrats indicatifs**, pas un code compilable isolément : les value objects et agrégats restent à définir dans le projet. Dans les handlers, résoudre le tenant à partir du contexte de sécurité et contrôler les permissions **avant** d'exécuter le cas d'usage. Les invariants métier restent dans le domaine ; les vérifications de cohérence inter-modules passent par des ports applicatifs. Les contraintes SQL restent l'ultime barrière contre les écritures incohérentes.

### Flux : définir un prix pour une boutique

1. Keycloak authentifie l'utilisateur ; Spring valide le JWT.
2. Le backend résout `tenantId` et les permissions de l'utilisateur (`PRODUCT_PRICE_UPDATE`).
3. L'API reçoit `storeId`, `productId` et `priceOverride` ; **aucun `tenantId` client**.
4. Le cas d'usage vérifie que la boutique est active et appartient au tenant, puis que le produit existe et appartient au tenant.
5. Il charge l'offre `StoreProduct` du même tenant et de la boutique, vérifie sa version, modifie le prix et enregistre un audit.
6. Il retourne le prix effectif et sa source (`DEFAULT` ou `STORE_OVERRIDE`).
7. Si une vérification échoue : aucune écriture partielle.

## 6. API REST proposée

| Méthode | Endpoint | Permission | Scope |
|---|---|---|---|
| `POST` | `/api/products` | `PRODUCT_CREATE` | tenant |
| `GET` | `/api/products` | `PRODUCT_READ` | tenant |
| `GET` | `/api/products/{productId}` | `PRODUCT_READ` | tenant |
| `PATCH` | `/api/products/{productId}` | `PRODUCT_UPDATE` | tenant |
| `POST` | `/api/categories` | `CATEGORY_CREATE` | tenant |
| `GET` | `/api/categories` | `CATEGORY_READ` | tenant |
| `PUT` | `/api/stores/{storeId}/products/{productId}` | `STORE_PRODUCT_MANAGE` | tenant admin ciblant un store |
| `PATCH` | `/api/stores/{storeId}/products/{productId}/price` | `PRODUCT_PRICE_UPDATE` | tenant admin ciblant un store |
| `GET` | `/api/stores/{storeId}/products` | `STORE_PRODUCT_READ` + accès store | store cible |

**Convention :** les endpoints de gestion des prix peuvent cibler n'importe quel store **du tenant** pour un `TENANT_ADMIN` ; les endpoints opérationnels du store exigent une affectation ou une autorisation explicite. Les chemins ne déterminent jamais le tenant.

### Exemples de payloads

```json
{
  "sku": "CIMENT-50KG",
  "name": "Ciment 50 kg",
  "categoryId": null,
  "unit": "BAG",
  "defaultSalePrice": 4000,
  "currency": "XOF"
}
```

```json
{
  "priceOverride": 4200
}
```

La valeur `null` pour `priceOverride` signifie « supprimer la surcharge locale ». Pour éviter toute ambiguïté avec un champ absent dans `PATCH`, exiger explicitement la présence du champ ou proposer `DELETE /api/stores/{storeId}/products/{productId}/price-override`.

## 7. Matrice de sécurité

| Action | TENANT_ADMIN | STORE_MANAGER | Utilisateur autre tenant |
|---|---|---|---|
| Créer / modifier un produit | Oui | Non par défaut | Non |
| Voir le catalogue du tenant | Oui | Oui, selon permission | Non |
| Activer un produit dans un store | Oui, tous ses stores | Non par défaut | Non |
| Définir un prix local | Oui, tous ses stores | Non par défaut | Non |
| Voir l'offre de son store | Oui | Oui, si rattaché et autorisé | Non |
| Voir le stock d'un autre store | Uniquement via permission explicite | Non | Non |

**Important :** un utilisateur rattaché à plusieurs stores n'obtient pas automatiquement tous les droits sur chacun. L'affectation et les permissions sont deux concepts distincts. `PLATFORM_ADMIN` ne reçoit pas automatiquement l'accès aux données métier des tenants.

## 8. Tests obligatoires et critères d'acceptation

### Tests métier

- **AC-01** : le tenant A crée `SKU-1`, puis le tenant B crée aussi `SKU-1` → deux produits indépendants.
- **AC-02** : deux créations concurrentes du même SKU dans A → une seule réussit ; l'autre obtient une erreur de conflit contrôlée (409).
- **AC-03** : l'admin du tenant A ne peut ni lire ni modifier le produit de B → réponse indiscernable d'un ID inexistant (404).
- **AC-04** : la catégorie de B ne peut pas être utilisée pour un produit de A ; rejet transactionnel et FK composite.
- **AC-05** : un produit de A ne peut pas être activé dans un store de B ; rejet applicatif et SQL.
- **AC-06** : un produit peut être actif dans Dakar et absent ou inactif dans Thiès.
- **AC-07** : prix par défaut 4 000 ; surcharge Dakar 4 200 ; Thiès sans surcharge → Dakar 4 200, Thiès 4 000 **si une offre existe dans chaque store**.
- **AC-08** : supprimer la surcharge Dakar rétablit le prix par défaut ; prix local `0` n'est pas interprété comme `null`.
- **AC-09** : changer le prix par défaut n'altère pas une surcharge locale.
- **AC-10** : un `STORE_MANAGER` sans permission ne peut pas changer le prix (403).
- **AC-11** : un `TENANT_ADMIN` peut changer le prix d'un store de son tenant même si ce n'est pas le store de sa session.
- **AC-12** : désactiver le produit ou l'offre le rend non vendable ; aucun historique n'est supprimé.
- **AC-13** : une mise à jour avec version périmée échoue proprement sans écraser la modification concurrente.
- **AC-14** : les listes sont filtrées par tenant, paginées et ne révèlent aucun produit d'un autre tenant.
- **AC-15** : une écriture SQL directe avec des identifiants tenant/store/product incompatibles échoue sur contrainte composite.

### Stratégie de tests

- **JUnit 5 + AssertJ** : invariants des agrégats et calcul du prix effectif.
- **Mockito** : handlers, contrôle d'autorisations, absence d'écriture en cas d'échec.
- **Testcontainers PostgreSQL + Flyway** : contraintes uniques, FK composites, isolation A/B, concurrence, migrations.
- **MockMvc / Spring Security Test** : JWT valide/invalide, `401`, `403`, `404`, absence de `tenantId` client, validation DTO.
- **Tests end-to-end React** : parcours création produit → activation dans deux boutiques → prix différents.
- **ArchUnit ou conventions de revue** : pas de dépendance du domaine à Spring/JPA ; éviter les repositories métier non scopés.

## 9. Découpage recommandé en tickets Jira

| Ticket | Résultat attendu | Dépendances |
|---|---|---|
| CAT-01 | Catégories tenant-scoped + migrations + tests | Tenant context |
| CAT-02 | Agrégat Product, création et unicité SKU par tenant | CAT-01 si catégorie obligatoire |
| CAT-03 | Recherche, consultation, modification et désactivation de Product | CAT-02 |
| CAT-04 | Offre StoreProduct et activation par boutique | CAT-02 + module Store |
| CAT-05 | Prix par défaut / surcharge locale + audit | CAT-04 |
| CAT-06 | Permissions Keycloak/Spring + PostgreSQL pour catalogue et prix | Identity + rôles |
| CAT-07 | Tests d'isolation et E2E complets | CAT-01 à CAT-06 |

**Séquence recommandée :** fixer les invariants et migrations, livrer CRUD produits tenant-scoped, ajouter les offres boutique, puis les prix locaux ; ne pas exposer les endpoints sensibles à de vrais clients avant CAT-06 et CAT-07.

## 10. Décisions ouvertes à faire valider par le PO

1. Une catégorie est-elle obligatoire pour chaque produit ?
2. Le prix par défaut est-il obligatoire et qui peut le modifier ?
3. Une nouvelle boutique reçoit-elle automatiquement toutes les offres du catalogue, ou démarre-t-elle sans produits activés ? **Recommandation : sans offres automatiques.**
4. Le prix `0 XOF` est-il permis ? **Recommandation : non pour une vente commerciale ordinaire ; si oui, cas d'usage explicite.**
5. Le SKU peut-il changer après une première vente ? **Recommandation : non.**
6. Les produits inactifs peuvent-ils être réactivés ? **Recommandation : oui, avec audit.**
7. Une boutique peut-elle avoir un prix inférieur au prix d'achat ? À traiter lorsque le coût d'achat sera modélisé ; ne pas bloquer le MVP sans règle validée.
8. Faut-il gérer plusieurs devises par tenant ? **MVP recommandé : XOF uniquement, modèle extensible.**
9. Les clients et fournisseurs seront-ils tenant-scoped ? **Recommandation MVP : oui.**
10. La consultation des prix de toutes les boutiques par le `TENANT_ADMIN` est-elle autorisée ? **Recommandation : oui.**

## 11. Définition of Done

- [ ] Décisions PO ci-dessus arbitrées et documentées.
- [ ] Migrations Flyway versionnées et validées sur PostgreSQL réel.
- [ ] Agrégats et value objects sans dépendance à Spring/JPA.
- [ ] DTO API implémentés en `record` avec validation Jakarta.
- [ ] Contrôle du tenant et des permissions côté backend, sans confiance dans les identifiants client.
- [ ] Contraintes d'unicité et FK composites testées.
- [ ] Pagination des listes et index SQL vérifiés.
- [ ] Tests cross-tenant et cross-store automatisés.
- [ ] Gestion de concurrence optimiste et erreurs API standardisées.
- [ ] Audit des modifications de prix opérationnel.
- [ ] Collection Postman et documentation API mises à jour.
- [ ] Aucun accès métier sans authentification et autorisation effectives hors profils de développement contrôlés.

---

**Décision d'architecture à retenir :** *le tenant possède le catalogue ; le store commercialise une sélection de produits avec ses prix ; le stock appartient au store ; les permissions déterminent qui peut agir sur chaque périmètre.*
