# CAT-C8 : Créer des produits en masse à partir d'un fichier

- **Statut :** décisions PO prises le 2026-12-31 (ci-dessous) ; validé par l'Architecte avec les corrections de la dernière section, qui priment sur le reste du ticket.
- **Décisions PO du 2026-12-31 :** les neuf recommandations Q1 à Q9 sont acceptées : tout ou rien ; SKU déjà au catalogue ignoré et signalé ; CSV seulement ; UTF-8, `;` ou `,` ; 5 000 lignes et 5 Mo ; vérification avant import ; `OWNER` et `MANAGER` ; livraison après C2 et avant C4 ; codes anglais.
- **Après la conception de CAT-C2 :** appliquer les ajustements du §10 de la validation dans `catalog-C2.md` (la branche part de `main` après la fusion de C2 ; la prochaine migration est `V3`).
- **Workflow :** BA → Architecte → Développeur → Lead Developer.
- **Sources :** `catalog-C1.md` (dont les corrections de l'Architecte), `CLAUDE.md`. `product_catalog.md` ne traite pas l'import.

## Titre

Importer des produits dans le catalogue d'un tenant

## Contexte / Pourquoi

Une entreprise qui démarre a déjà des centaines ou des milliers de références, souvent dans un tableur. Les saisir une à une (C1) est long et source d'erreurs, et freine la mise en service. Elle doit pouvoir les créer en une opération, et savoir précisément quelles lignes corriger.

## Acteur(s)

- `OWNER` et `MANAGER` : importent [Q7].
- `STAFF` : aucun accès.

## User stories

- En tant qu'`OWNER` ou `MANAGER`, je veux créer mes produits à partir d'un fichier, afin de constituer mon catalogue sans saisie unitaire.
- En tant qu'`OWNER` ou `MANAGER`, je veux vérifier mon fichier avant d'importer, afin de corriger les erreurs sans rien modifier.
- En tant qu'`OWNER` ou `MANAGER`, je veux un rapport par ligne, afin de savoir quoi corriger dans mon tableur.

## Le fichier

| Colonne | Obligatoire | Règle (identique à C1) |
|---|---|---|
| `sku` | oui | 80 caractères au plus, format C1, normalisé en majuscules |
| `name` | oui | 200 caractères au plus |
| `description` | colonne et valeur facultatives | 2000 caractères au plus |
| `unit` | oui | `PIECE`, `BAG`, `BOX`, `KG`, `LITRE`, `METRE`, écriture exacte |

```
sku;name;description;unit
CIMENT-50KG;Ciment 50 kg;;BAG
FER-12;Fer à béton 12 mm;"Barre de 12 m ; haute adhérence";PIECE
```

- CSV [Q3], UTF-8 avec ou sans BOM, séparateur `;` ou `,` reconnu sur la ligne d'en-tête [Q4].
- La première ligne porte les noms de colonnes, dans n'importe quel ordre, sans tenir compte de la casse [Q9].
- Une valeur contenant le séparateur, un guillemet ou un retour à la ligne est entre guillemets ; un guillemet se double.
- Les lignes entièrement vides (fréquentes en fin de tableur) sont ignorées.
- Une colonne inconnue, en double ou obligatoire absente fait refuser le fichier. Ainsi, personne ne croit avoir importé des prix avec une colonne `price` ignorée.

## Critères d'acceptation

### Vérification et import

1. **Nominal.** Given un fichier de 3 lignes valides aux SKU nouveaux, when un `OWNER` ou un `MANAGER` d'une organisation `ACTIVE` l'importe, then 3 produits `ACTIVE` sont créés dans son tenant, avec les mêmes règles que la création unitaire, et le rapport indique 3 créés.
2. **Vérification sans écriture** [Q6]. Given un fichier quelconque lisible, when il demande la vérification, then il reçoit le même rapport qu'à l'import (à créer, ignorés, en erreur) et rien n'est écrit.
3. **Une ligne invalide** [Q1]. Given 100 lignes dont 2 invalides, when il importe, then rien n'est créé et le rapport liste les 2 lignes.
4. **Toutes les erreurs d'un coup.** Given plusieurs lignes et plusieurs champs invalides, then le rapport les liste tous, sans s'arrêter au premier.
5. **Numéro de ligne.** Given une description sur plusieurs lignes avant une ligne en erreur, then le numéro signalé est celui de la ligne vue dans le tableur (en-tête = 1).

### Doublons et ré-import

6. **Doublon dans le fichier.** Given `abc-1` en ligne 2 et `ABC-1 ` en ligne 9, then les deux lignes sont signalées `IMPORT_DUPLICATE_SKU_IN_FILE`, même si leurs contenus sont identiques.
7. **SKU déjà au catalogue** [Q2]. Given `CIMENT-50KG` existe, actif ou non, when le fichier le contient, then la ligne est « ignorée, déjà au catalogue », le produit n'est pas modifié et les autres lignes sont créées.
8. **Ré-import du même fichier** [Q2]. Given un fichier déjà importé, when il est renvoyé, then 0 créé, toutes les lignes ignorées, aucune erreur.
9. **Autre tenant.** Given un SKU présent seulement chez le tenant B, when A l'importe, then il est créé chez A, sans rien révéler de B.
10. **Création concurrente.** Given un SKU du fichier créé par quelqu'un d'autre pendant l'import, then rien n'est créé par cet import, 409 `PRODUCT_SKU_ALREADY_EXISTS`, et un nouvel essai aboutit en ignorant ce SKU.

### Fichier refusé en bloc

11. **Illisible.** Given un classeur `.xlsx`, un fichier binaire, des guillemets non fermés ou un encodage non accepté, then le fichier est refusé avec un code explicite, sans caractères accentués abîmés en base.
12. **En-tête.** Given une colonne obligatoire absente, inconnue ou en double, then le fichier est refusé.
13. **Vide.** Given aucune ligne de données, then le fichier est refusé.
14. **Trop grand** [Q5]. Given plus de 5 000 lignes de données ou plus de 5 Mo, then refus sans aucune création.

### Accès et état

15. **Non authentifié** : 401 `TENANT_NOT_RESOLVED`. **`STAFF`** : 403 `ACCESS_DENIED`.
16. **Organisation non `ACTIVE`.** Given un fichier valide, when il vérifie ou importe, then 409 `ORGANIZATION_<STATE>` et rien n'est écrit.

## Règles métier

- L'import **crée** des produits. Il n'en modifie, désactive ni supprime aucun [Q2].
- Un import est tout ou rien : une seule ligne en erreur empêche toute création [Q1]. Une ligne ignorée (déjà au catalogue) n'est pas une erreur.
- Toutes les règles produit de C1 s'appliquent à chaque ligne. L'import n'est pas un moyen de les contourner.
- Le tenant est celui de l'utilisateur, jamais celui du fichier. Il n'y a pas de colonne `tenantId`, `productId` ni `status`.
- Chaque produit créé est le même fait métier que la création unitaire (`ProductCreated`, un par produit).
- Aucun produit n'est mis en vente ni stocké dans une boutique.
- Le fichier déposé n'est pas conservé.

### Valeurs venant d'un tableur

- Un tableur peut avoir transformé un SKU avant l'envoi : zéro de tête perdu (`00123` → `123`), grand nombre en notation scientifique, référence prise pour une date. Le système ne peut pas toujours le détecter. La vérification préalable et le modèle de fichier doivent le signaler à l'utilisateur.
- **Injection de formules.** Un nom ou une description commençant par `=`, `+`, `-`, `@`, une tabulation ou un retour chariot reste une donnée valide, enregistrée telle quelle. **Tout export vers un tableur**, y compris un rapport d'erreurs téléchargé par le front, doit neutraliser ces valeurs. C8 n'exporte aucun fichier côté backend : l'exigence est à transmettre à `quine-erp-front` et à tout futur export.
- Le rapport ne recopie pas les noms ni les descriptions : seulement le numéro de ligne, la colonne, le code et le SKU (80 caractères au plus).

## Endpoints proposés

Tous **tenant-scoped**, `OWNER` et `MANAGER` [Q7]. `X-Store-Id` est ignoré. Corps `multipart/form-data`, partie `file`.

| Endpoint | Effet | Succès |
|---|---|---|
| `POST /api/products/imports/preview` | vérifie, n'écrit rien | 200, rapport (même avec des lignes en erreur) |
| `POST /api/products/imports` | importe | 200, rapport |

Rapport : `{totalRows, createdCount, skippedCount, errorCount, skipped:[{row, sku}], errors:[{row, column, code, sku}]}`. En vérification, `createdCount` est le nombre de produits qui seraient créés.

Les deux routes sont à lister dans `SecurityConfiguration` (sinon `OWNER` seul).

### Erreurs du fichier

| Statut | Code | Quand |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Partie `file` absente ou vide, requête mal formée |
| 413 | `IMPORT_FILE_TOO_LARGE` | Taille dépassée |
| 422 | `IMPORT_FILE_UNREADABLE` | Format, encodage ou guillemets |
| 422 | `IMPORT_INVALID_HEADER` | Colonne absente, inconnue ou en double |
| 422 | `IMPORT_NO_ROWS` | Aucune ligne de données |
| 422 | `IMPORT_TOO_MANY_ROWS` | Limite de lignes dépassée |
| 422 | `IMPORT_HAS_INVALID_ROWS` | À l'import seulement : au moins une ligne en erreur |

Plus le contrat commun : 401, 403, 409 (`ORGANIZATION_<STATE>`, `PRODUCT_SKU_ALREADY_EXISTS`, `CONCURRENT_MODIFICATION`, `DATA_INTEGRITY_VIOLATION`).

### Codes par ligne

`VALIDATION_FAILED` (valeur obligatoire absente, trop longue, ou nombre de valeurs incohérent avec l'en-tête), `INVALID_SKU`, `INVALID_PRODUCT_NAME`, `INVALID_PRODUCT_DESCRIPTION`, `INVALID_UNIT`, `IMPORT_DUPLICATE_SKU_IN_FILE`.

**Ordre des contrôles** (aligné sur C1, K1) : 401, 403, 400, puis le fichier (413, 422), les valeurs des lignes (422), l'état de l'organisation (409), l'unicité.

## Position et dépendances

- **Dépend de C1** (PR #32, non fusionnée). Ne dépend ni des boutiques, ni des prix, ni des catégories.
- **Ordre recommandé** [Q8] : C1 → C2 → **C8** → C4 → C5 → C6 → C7. C2 permet de corriger ou désactiver un produit mal importé, puisqu'aucune suppression n'existe. C3 reste libre après C2.

### Effet des tranches suivantes sur le fichier

Chaque nouvelle colonne est **facultative**, pour qu'un ancien fichier reste accepté. La tranche qui l'introduit l'ajoute à l'import, ou le reporte explicitement.

| Tranche | Effet | À trancher alors |
|---|---|---|
| C2 | Aucune colonne. Rend possible une future mise à jour en masse | Mise à jour par import : ticket séparé |
| C3 | Colonne `category` | Catégorie inconnue : ligne en erreur (recommandé) ou création automatique |
| C4 | Colonne `defaultPrice`, sans colonne devise (celle de l'organisation) | Virgule décimale, séparateurs de milliers, droit de fixer un prix (si `OWNER` seul, un `MANAGER` ne peut pas importer de prix) |
| C5, C6 | Aucune colonne. Offres et prix par boutique feraient un import distinct | Besoin réel ou non |
| `inventory` | Stock initial : import distinct, par boutique | Ticket du module stock |

## Hors périmètre

- Mise à jour, désactivation ou suppression en masse.
- Export du catalogue.
- Import de catégories, prix, offres par boutique, stock, images, codes-barres.
- Formats `.xlsx`, `.ods`, correspondance libre de colonnes.
- Traitement en arrière-plan, suivi de progression, historique des imports, audit côté tenant.
- Écrans front, dont le modèle de fichier téléchargeable et l'aide à la saisie.

## Definition of Done

- Tests unitaires de la lecture du fichier (BOM, `;` et `,`, guillemets, lignes vides, encodage refusé) et du cas d'usage.
- Tests web : codes, ordre des contrôles, taille maximale.
- Test d'intégration PostgreSQL : tout ou rien, création concurrente, isolation entre deux tenants, fichier à la limite de lignes.
- Routes et rôles dans `bootstrap`, collection Postman et `CLAUDE.md` à jour.

## Points laissés à l'Architecte

- `ApiErrorResponse` ne contient que `{code, message, timestamp}`. Comment `IMPORT_HAS_INVALID_ROWS` porte-t-il la liste des erreurs ? Proposition : le même corps, complété par `errors`.
- La limite de taille d'envoi par défaut de Spring (1 Mo par fichier) est inférieure à la limite proposée, et son dépassement doit donner le code ci-dessus.
- `strip()` ne retire pas l'espace insécable, fréquent dans les tableurs : un SKU qui en contient serait refusé (`INVALID_SKU`). Conserver ce comportement ou le traiter comme une espace ?
- Durée d'un import de 5 000 lignes dans une seule transaction.

## Questions au product owner

**Q1. Que faire si certaines lignes sont invalides ?**
- **A (recommandée)** : tout ou rien. On corrige le fichier et on recommence ; le catalogue n'est jamais à moitié chargé.
- B : créer les lignes valides et rapporter les autres. Plus rapide, mais l'utilisateur doit suivre ce qui manque.

**Q2. Que faire d'un SKU déjà au catalogue ?**
- **A (recommandée)** : ignorer la ligne et la signaler. Un fichier complété peut être renvoyé sans le nettoyer. Limite : une correction de nom dans le fichier n'est pas appliquée.
- B : le traiter comme une erreur (refuse le fichier si Q1 = A).
- C : mettre à jour le produit. Demande C2 et des règles d'écrasement (cellule vide, unité).

**Q3. Quels formats ?**
- **A (recommandée)** : CSV seulement. L'utilisateur fait « Enregistrer sous CSV ».
- B : CSV et `.xlsx`. Plus confortable, plus coûteux à livrer et à sécuriser.

**Q4. Quels encodages accepter ?** Le CSV ordinaire d'un Excel en français n'est généralement pas en UTF-8 et utilise `;`.
- **A (recommandée)** : UTF-8 seulement (« CSV UTF-8 » dans Excel), avec un refus clair sinon.
- B : accepter aussi Windows-1252. Moins de refus, mais un autre encodage (certains CSV sous Mac) abîmerait les accents sans alerte.

**Q5. Quelles limites ?** Quelle est la taille du plus gros catalogue attendu ?
- **A (recommandée)** : 5 000 lignes et 5 Mo par fichier ; au-delà, découper.
- B : 1 000 lignes.
- C : 20 000 lignes ou plus, ce qui impose sans doute un traitement en arrière-plan.

**Q6. Faut-il une vérification avant import ?**
- **A (recommandée)** : oui. Elle permet de voir les lignes ignorées et les SKU transformés avant de créer des produits non supprimables.
- B : non, l'import seul suffit (le tout ou rien protège déjà des erreurs détectables).

**Q7. Qui peut importer ?**
- **A (recommandée)** : `OWNER` et `MANAGER`, comme la création unitaire.
- B : `OWNER` seul, vu le volume d'une erreur.

**Q8. Quand livrer C8 ?**
- **A (recommandée)** : après C2 et avant C4.
- B : juste après C1, si un client attend pour démarrer. Les erreurs d'import ne seraient alors pas corrigeables avant C2.
- C : après C4, pour importer les prix dès la première version.

**Q9. Dans quelle langue sont les noms de colonnes et les unités ?**
- **A (recommandée)** : les codes anglais de l'API (`sku`, `name`, `unit`, `BAG`) ; le front fournit un modèle et une notice en français.
- B : accepter aussi des libellés français (`nom`, `unité`, `Sac`). La liste des synonymes est à fournir.

## Validation Architecte (CAT-C8)

**Verdict :** ticket faisable, conception validée avec les corrections du §1, qui priment sur le reste du ticket. Les décisions PO Q1 à Q9 ne sont pas rouvertes. Vérification faite par lecture du code de `feature/catalog-c1` et inspection des jars Spring et Tomcat. Aucun build ni test lancé. Les comportements non vérifiés sont signalés « à prouver ».

**Dépendance à C2 : aucune dans la conception.** C8 s'implémente sur C1 seul.
- C8 n'ajoute ni colonne, ni migration, ni méthode qui attende C2.
- `ProductStatus.INACTIVE` existe déjà. La détection « déjà au catalogue » ignore le statut. AC7 (produit inactif) se teste en insérant directement une ligne `INACTIVE`.
- L'ordre C2 puis C8 reste une raison produit (corriger un import erroné).
- Points de contact à la fusion : `ProductRepository`, `ProductRepositoryAdapter`, `CatalogConfiguration`, `SecurityConfiguration`, Postman, `CLAUDE.md`.
- Si C2 change une règle des value objects, l'import en hérite.
- La branche C8 part de `main` après la fusion de la PR #32.

### 1. Corrections et précisions au ticket

| # | Point | Décision |
|---|---|---|
| K1 | « Une valeur commençant par une tabulation ou un retour chariot est enregistrée telle quelle » | **Faux.** `ProductName` et `ProductDescription` font `strip()`, qui retire tabulation et CR en tête. Ils sont retirés, comme en création unitaire. `=`, `+`, `-`, `@` sont conservés. La consigne d'export au front reste valable. |
| K2 | AC5, numéro de ligne | C'est le numéro d'**enregistrement CSV** (ligne du tableur), pas la ligne physique du fichier. En-tête = 1. Les lignes vides comptent dans la numérotation. |
| K3 | Ordre des contrôles | 401, 403 (filtre de sécurité), puis 413 et multipart illisible (avant le contrôleur), 400 partie absente ou vide, 422 fichier, 422 lignes, 409 état, 409 unicité. |
| K4 | `errorCount` | Nombre de **lignes** en erreur (pas d'erreurs). `totalRows = createdCount + skippedCount + errorCount`. En vérification, `createdCount` compte les lignes valides et nouvelles même si `errorCount > 0` : le front doit tester `errorCount == 0`. |
| K5 | Longueurs | L'import mesure après nettoyage des cellules. La création unitaire mesure la valeur brute (C1, K3). Une cellule de 80 caractères suivie d'un espace passe donc à l'import. |
| K6 | « 5 Mo » | 5 × 1024 × 1024 octets (`5MB` au sens de Spring). |
| K7 | Refus 413 d'un très gros envoi | Au-delà de `max-swallow-size`, Tomcat peut couper la connexion et le client ne reçoit pas le 413. Le front doit contrôler la taille avant l'envoi. |

### 2. Points laissés à l'Architecte

**A1. Corps de `IMPORT_HAS_INVALID_ROWS`.** `ApiErrorResponse` et `web-shared` ne changent pas. `catalog` a son propre record, sur-ensemble du contrat :

`ImportErrorResponse(String code, String message, Instant timestamp, List<Row> errors)`, avec `Row(int row, String column, String code, String sku)`.

Le corps ne contient ni compteurs ni `skipped` : au moment de ce 422, l'état de l'organisation n'est pas encore contrôlé, donc le catalogue n'est pas lu. La liste n'est pas tronquée (AC4).

**A2. Limites d'envoi et 413.** Vérifié : `DispatcherServlet.doDispatch` appelle `checkMultipart` **avant** `getHandler`. Une advice limitée à un module (`basePackageClasses`) ne verrait donc pas l'exception. Le mapping va dans `GenericExceptionAdvice` (`web-shared`) :

| Exception | Réponse |
|---|---|
| `MaxUploadSizeExceededException` | 413 `IMPORT_FILE_TOO_LARGE`, `The uploaded file is too large` |
| `MultipartException` | 400 `VALIDATION_FAILED`, `A non-empty multipart 'file' part is required` |

- Le code porte `IMPORT_` dans un composant partagé : c'est assumé, car les seuls envois de fichiers prévus sont des imports.
- `resolve-lazily=true`, qui permettrait une advice de module, est écarté : le comportement dépendrait alors de qui lit les paramètres en premier.
- Utiliser `HttpStatus.CONTENT_TOO_LARGE`.

Dans `bootstrap/src/main/resources/application.yaml` :

```yaml
spring:
servlet:
  multipart:
    max-file-size: 5MB
    max-request-size: 6MB
    file-size-threshold: 5MB   # le fichier reste en mémoire, jamais sur disque
server:
tomcat:
  max-swallow-size: 20MB
```

- Ces limites valent pour toute l'application.
- Chaîne de sécurité : rien à changer hors des routes. CSRF est désactivé et la lecture du jeton dans le corps n'est pas activée, donc le multipart n'est pas analysé avant l'authentification.
- Tomcat : `maxPostSize` ne limite pas les parties fichier quand la servlet a une configuration multipart, et la requête n'a qu'une partie. Aucun autre réglage. Le test 413 sur serveur réel le prouve.

**A3. Espaces insécables : les traiter comme des espaces, aux extrémités seulement.**
- Le lecteur CSV nettoie chaque cellule, en tête et en fin : `Character.isWhitespace`, plus U+00A0, U+2007 et U+202F.
- À l'intérieur d'une valeur, rien n'est modifié. Un SKU avec une espace interne, insécable ou non, donne `INVALID_SKU`.
- Le domaine et la création unitaire ne changent pas.
- Seul écart avec C1 : `" BAG "` est accepté à l'import (`UnitOfMeasure.parse` ne nettoie pas). La casse reste exacte.

**A4. 5 000 lignes : une seule transaction, traitement synchrone.**
- Pas de `add` en boucle : il fait un `saveAndFlush` par produit, coût quadratique.
- Une lecture groupée des SKU existants, puis une insertion par lots JDBC (§5).
- Pas de `clear()` ni de délai de transaction.
- La durée n'est pas mesurée : le test d'intégration à la limite la relève, et elle est indiquée dans la PR.

### 3. Domaine (`com.zim.catalog.domain`)

- Aucun nouvel agrégat, événement ni règle. Aucune migration.
- `Sku`, `ProductName`, `ProductDescription` : la constante `MAX` devient `public static final int MAX_LENGTH`, réutilisée par la validation des lignes.
- `ProductRepository`, deux méthodes :
- `Set<Sku> findExistingSkus(TenantId tenantId, Collection<Sku> skus)`
- `void addAll(Collection<Product> products)`, qui lève `PRODUCT_SKU_ALREADY_EXISTS` comme `add`
- Un produit est créé par `Product.create`, avec `ProductCreated` (un par produit).
- `ProductSkuMustBeUniqueRule` sert à la traduction de la contrainte. Elle ne sert pas à l'import normal, où un SKU existant est ignoré.

### 4. Application (`com.zim.catalog.application`)

**Placement du CSV :** c'est un format d'entrée. L'application déclare un port, l'infrastructure l'implémente. L'application ne voit ni `MultipartFile` ni le CSV.

| Élément | Signature |
|---|---|
| `port.ProductFileReader` | `int MAX_ROWS = 5000;` `ProductFile read(byte[] content);` |
| `port.ProductFile` | `record(List<Row> rows)` avec `Row(int number, boolean wellFormed, String sku, String name, String description, String unit)`. Cellules nettoyées, `""` si absentes, lignes vides exclues. |
| `command.ImportProductsCommand` | `(TenantId tenantId, byte[] content)` |
| `query.PreviewProductImportQuery` | `(TenantId tenantId, byte[] content)` |
| `importing.ProductImportValidator` | Classe pure, sans base : `ValidatedImport validate(ProductFile)` |
| `importing.ValidatedImport` | `(int totalRows, List<ProductLine> validLines, List<RowError> errors)` avec `ProductLine(int row, Sku sku, ProductName name, ProductDescription description, UnitOfMeasure unit)` |
| `result.ProductImportReport` | `(int totalRows, int createdCount, int skippedCount, int errorCount, List<SkippedRow> skipped, List<RowError> errors)` |
| `result.SkippedRow`, `result.RowError` | `(int row, String sku)`, `(int row, String column, String code, String sku)` |
| `exception.InvalidImportFileException extends DomainException` | Fabriques `unreadable`, `invalidHeader`, `noRows`, `tooManyRows`. Le mapping générique donne déjà 422. |
| `exception.ImportHasInvalidRowsException extends RuntimeException` | `code()`, `errors()`. Message : `The file has invalid rows; nothing was imported` |
| `handler.PreviewProductImportHandler` | `ProductImportReport handle(PreviewProductImportQuery)` ; dépend du lecteur, du validateur, de `ProductRepository` et `TenantActivity` |
| `handler.ImportProductsHandler` | `ProductImportReport handle(ImportProductsCommand)` ; dépend en plus de `ProductIdGenerator`, `EventIdGenerator`, `ClockProvider`, `DomainEventPublisher` |

**Validation d'une ligne** (toutes les erreurs, sans s'arrêter) :
- `wellFormed == false` : une seule erreur `VALIDATION_FAILED`, `column = null`, `sku = null`. Aucun autre contrôle sur la ligne.
- `sku`, `name`, `unit` vides : `VALIDATION_FAILED`.
- Valeur trop longue (`sku` 80, `name` 200, `description` 2000) : `VALIDATION_FAILED`.
- Sinon, construire le value object, attraper `InvalidValueException` et reprendre son code (`INVALID_SKU`, etc.).
- Doublons : sur le SKU **normalisé** de toute ligne au SKU valide, même si ses autres champs sont faux. Toutes les occurrences reçoivent `IMPORT_DUPLICATE_SKU_IN_FILE`, `column = "sku"`.
- `column` vaut `sku`, `name`, `description`, `unit` ou `null`. Tri par ligne, puis dans cet ordre de colonnes.
- `sku` rapporté : la forme en majuscules si valide, sinon la valeur nettoyée tronquée à 80 sans couper une paire de substitution, `null` si vide.
- Une erreur l'emporte sur « déjà au catalogue ».

**Déroulé de la vérification :**
1. `read` (422 fichier).
2. `validate`.
3. `requireActive` (409).
4. `findExistingSkus` sur les SKU des lignes valides.
5. Rapport.

**Déroulé de l'import :**
1. `read`.
2. `validate`. S'il y a des erreurs, lever `ImportHasInvalidRowsException`.
3. `requireActive`.
4. `findExistingSkus`.
5. Créer les produits des lignes restantes, **triés par SKU**, avec un même `createdAt` pour tout l'import.
6. `addAll`.
7. Publier les événements.

Si tout est déjà au catalogue : 200, `createdCount = 0`.

**Le tri par SKU est obligatoire.** Sans lui, deux imports simultanés aux SKU communs dans des ordres différents peuvent provoquer un interblocage PostgreSQL, qu'aucun mapping actuel ne traite (500). Avec un ordre commun, le second attend puis reçoit 409 `PRODUCT_SKU_ALREADY_EXISTS`.

### 5. Infrastructure

**`infrastructure.file.CsvProductFileReader` : analyseur écrit à la main, sans bibliothèque.** Le BOM de dépendances Spring Boot 4.1.0 ne gère pas `commons-csv`, absent du projet. Le besoin est petit et strict (numéro d'enregistrement, lignes vides comptées, arrêt anticipé).

1. **Encodage.** `CharsetDecoder` UTF-8 avec `CodingErrorAction.REPORT`, puis retrait d'un BOM en tête. `IMPORT_FILE_UNREADABLE` si :
 - le décodage échoue (Windows-1252 accentué, UTF-16 avec BOM) ;
 - le texte contient U+0000 ou U+FFFD ;
 - le contenu commence par `PK\u0003\u0004` (classeur `.xlsx` ou `.ods`).

 Il n'y a pas de détection ni de repli vers un autre encodage.
2. **Séparateur.** `;` si la première ligne physique en contient un, sinon `,`. La tabulation n'est pas acceptée.
3. **Grammaire (RFC 4180 stricte).**
 - Fins d'enregistrement `\r\n`, `\n` ou `\r`.
 - Un champ est entre guillemets seulement si `"` est son premier caractère. `""` vaut un guillemet.
 - Les retours à la ligne dans les guillemets sont conservés tels quels.
 - `IMPORT_FILE_UNREADABLE` pour un guillemet non fermé, un guillemet au milieu d'un champ non protégé, ou un caractère autre que séparateur ou fin de ligne après le guillemet fermant.
 - Le message peut citer le numéro de ligne, jamais le contenu.
4. **En-tête** (premier enregistrement). Nettoyage des cellules puis `toLowerCase(Locale.ROOT)`. `IMPORT_INVALID_HEADER` pour :
 - une colonne inconnue ou en double ;
 - `sku`, `name` ou `unit` absente ;
 - une première ligne vide ;
 - plus de 50 cellules.

 Les colonnes **finales** au nom vide sont tolérées si toutes leurs valeurs sont vides (fréquent en export tableur). Une valeur dans une telle colonne rend la ligne mal formée.
5. **Lignes.** Lecture en flux.
 - Un enregistrement dont toutes les cellules sont vides est ignoré mais numéroté, sans être conservé.
 - Nombre de cellules différent de celui de l'en-tête : `wellFormed = false`.
 - Ne pas conserver plus de cellules que l'en-tête n'en compte, plus une.
 - Au 5 001e enregistrement non vide : `IMPORT_TOO_MANY_ROWS`, arrêt immédiat.
 - Aucune ligne de données : `IMPORT_NO_ROWS`.

**Persistance :**
- `SpringDataProductRepository` : `@Query("select p.sku from ProductEntity p where p.tenantId = :tenantId and p.sku in :skus") List<String> findSkus(...)`.
- `findExistingSkus` renvoie un ensemble vide sans requête si l'entrée est vide.
- `ProductRepositoryAdapter.addAll` :
- `entityManager.unwrap(Session.class).setJdbcBatchSize(500)`, puis `repository.saveAll(...)`, puis `repository.flush()` ;
- même `catch` que `add` sur `uk_products_tenant_sku` ;
- l'adaptateur reçoit donc un `EntityManager` (partagé) au constructeur ;
- aucun réglage Hibernate global.
- **À prouver par le test de concurrence :** le nom de la contrainte doit rester extrait lorsque l'erreur vient d'un lot JDBC. Sinon la réponse serait `DATA_INTEGRITY_VIOLATION`.

**`CatalogConfiguration` :** beans `ProductFileReader`, `ProductImportValidator` et les deux handlers, enveloppés par `transactional(...)`. La vérification est en `readOnly`.

**Événements :** publication synchrone, sans outbox ni consommateur. Un futur écouteur synchrone sera appelé 5 000 fois dans la transaction.

### 6. Présentation (`com.zim.catalog.presentation.rest`)

`ProductImportController`, `@RequestMapping("/api/products/imports")`, tenant-scoped, un appel à `currentTenant()` par requête.

| Méthode | Route | Succès |
|---|---|---|
| `importProducts` | `@PostMapping` | 200 `ProductImportResponse` |
| `preview` | `@PostMapping("/preview")` | 200 `ProductImportResponse` |

- Paramètre : `@RequestPart(name = "file", required = false) MultipartFile file`.
- `file == null || file.isEmpty()` : `throw new MultipartException(...)`, donc 400. Une requête non multipart suit le même chemin.
- Ne pas mettre `consumes` : le 415 par défaut sortirait du contrat.
- Le nom et le type MIME du fichier sont ignorés.
- `response.ProductImportResponse` reprend exactement les champs de `ProductImportReport`.
- `CatalogApiExceptionHandler` ajoute `ImportHasInvalidRowsException`, 422, corps `ImportErrorResponse`. Sa portée par `ProductController.class` couvre le nouveau contrôleur (même paquet).
- Aucun DTO de requête : le test de garde ne change pas.

**`bootstrap` :**
- `QuineApplication` : `@Import(ProductImportController.class)`.
- `SecurityConfiguration`, avant `anyRequest()` :

```java
.requestMatchers(HttpMethod.POST,
  "/api/products/imports", "/api/products/imports/preview")
.hasAnyRole(OWNER, MANAGER)
```

### 7. Multi-tenancy

- Le tenant vient uniquement de l'authentification. Un fichier contenant une colonne `tenantId`, `productId` ou `status` est refusé (colonne inconnue).
- `findExistingSkus` filtre par tenant : aucun SKU d'un autre tenant n'est révélé.
- Agrégat et routes classés tenant. `X-Store-Id` est ignoré et le test cross-store n'est pas requis.

### 8. Tests

| Couche | Tests |
|---|---|
| `CsvProductFileReader` | BOM, `;` et `,`, guillemets doublés, CR, LF, CRLF, multiligne et numérotation, lignes vides et `;;;`, colonnes finales vides, insécables, Windows-1252, UTF-16, ZIP, NUL, U+FFFD, guillemets fautifs, en-têtes fautifs, casse de l'en-tête avec locale `tr`, 5 000 et 5 001 lignes |
| `ProductImportValidator` | Tous les codes par ligne, plusieurs erreurs par ligne, doublons, troncature du SKU |
| Handlers (`InMemoryCatalog` étendu) | AC1 à AC9, ordre 422 lignes avant 409, rien d'écrit ni publié en cas de refus, un événement par produit, tri des SKU, deux tenants |
| Web `catalog` (MockMvc) | Forme exacte des deux corps, 400 (absente, vide, non multipart), 401, 409, 422. MockMvc n'applique pas les limites de taille. |
| `web-shared` | 413 et 400 dans `GenericExceptionAdviceTest` |
| PostgreSQL `ProductImportIT` | Tout ou rien avec violation en milieu de lot, inactif ignoré, deux tenants, 5 000 lignes (durée relevée, sans seuil strict) |
| PostgreSQL `ProductConcurrencyIT` | Import contre création unitaire. Deux imports aux SKU communs en ordre inverse, synchronisés après `findExistingSkus` : un succès, un `PRODUCT_SKU_ALREADY_EXISTS`, pas d'interblocage, puis le nouvel essai réussit (AC10) |
| `bootstrap` `AuthenticationEndToEndIT` (serveur réel) | `OWNER` et `MANAGER` 200, `STAFF` 403, sans jeton 401, organisation suspendue 409, fichier de plus de 5 Mo en 413 et requête de plus de 6 Mo en 413. La boucle « 401 sur toute route » couvre les deux routes sans changement. |

Les `*IT` se lancent explicitement (Docker requis).

### 9. Postman et documentation

- Dossier « Catalog / Import » : vérification, import, ré-import, lignes invalides, en-tête invalide, `STAFF` en 403.
- Petits CSV d'exemple dans `docs/postman/files/` (Newman : `--working-dir`), sans identifiants.
- `CLAUDE.md` :
- les deux routes d'import ;
- le 413 `IMPORT_FILE_TOO_LARGE` et le 400 multipart dans les mappings génériques ;
- les limites d'envoi ;
- l'exception au contrat d'erreur, `errors` sur `IMPORT_HAS_INVALID_ROWS`.
- À transmettre à `quine-erp-front` :
- neutraliser les formules dans tout export, y compris la colonne `sku` du rapport ;
- contrôler la taille avant l'envoi ;
- fournir un modèle CSV UTF-8 et avertir sur les SKU transformés par le tableur.

### 10. Risques et questions ouvertes

- Une suspension validée pendant l'import laisse passer l'import (risque déjà accepté en C1).
- Un guillemet isolé dans un fichier retouché à la main fait refuser tout le fichier. Excel protège ces valeurs lui-même.
- Aucune limitation de débit : des imports répétés chargent la mémoire et la base. À traiter avant la production, hors de ce ticket.
- La conception ajoute au contrat la tolérance des colonnes finales vides et celle des insécables en bord de cellule. À porter à la connaissance du PO et du front.
- Aucune question ne bloque le développement.
