# LIST-1 : filtre par unité des produits et recherche des utilisateurs

- **Statut :** validé par l'Architecte, prêt à développer.
- **Demandeur :** l'équipe front.
- **Workflow :** BA → Architecte → Développeur → Lead Developer.
- **Sources :** `CLAUDE.md`, `catalog-C2.md`, code de `identity/` et `catalog/`.
- **Découpage :** deux petites évolutions indépendantes (A : `catalog`, B : `identity`), réunies à la demande. Elles peuvent être livrées séparément.

## Titre

Filtrer les produits par unité et retrouver les utilisateurs

## Contexte / Pourquoi

Le catalogue se filtre par texte et par statut, mais pas par unité. La liste des utilisateurs est renvoyée entière, sans recherche, filtre ni pagination : retrouver un compte ou voir qui est rattaché à une boutique oblige à tout parcourir.

## Acteur(s)

- Partie A : `OWNER` et `MANAGER`.
- Partie B : `OWNER` seul (inchangé).

## User stories

- En tant qu'`OWNER` ou `MANAGER`, je veux filtrer les produits par unité, afin de ne voir que les références vendues d'une même façon.
- En tant qu'`OWNER`, je veux chercher un utilisateur par son e-mail et filtrer par rôle, état et boutique, afin de trouver vite le compte à gérer.

## Critères d'acceptation

### A. Filtre par unité

1. **Nominal.** Given des produits en `BAG` et en `KG`, when `GET /api/products?unit=BAG`, then 200 avec les seuls produits en `BAG`, triés par SKU comme aujourd'hui.
2. **Combinaison.** Given `unit` avec `q` et `status`, then les trois critères s'appliquent ensemble. `totalElements` compte tous les résultats filtrés, pas seulement ceux de la page.
3. **Sans unité.** Given `unit` absent, then le comportement actuel est inchangé.
4. **Aucun résultat.** Then 200, `items` vide, `totalElements` 0.
5. **Valeur inconnue.** Given `unit=TONNE`, `unit=bag` ou `unit=` (vide), then 400 `VALIDATION_FAILED`, message `unit: unknown value`, sans la valeur reçue.
6. **Isolation.** Given une unité utilisée seulement par le tenant B, when A filtre dessus, then page vide.

### B. Recherche et filtres des utilisateurs

7. **Recherche.** Given `q=diop`, then les utilisateurs du tenant dont l'e-mail contient ce texte, sans tenir compte de la casse ni des accents (`q=DÏOP` trouve `awa.diop@…`).
8. **Caractères ordinaires.** Given `q` contenant `%` ou `_`, then ils sont cherchés tels quels.
9. **`q` blanc ou absent.** Then aucun filtre sur le texte. Un `q` réduit à des signes diacritiques donne une liste vide, comme pour les produits.
10. **Rôle.** Given `role=OWNER`, `MANAGER` ou `STAFF`, then seuls les utilisateurs de ce rôle.
11. **État.** Given `active=true` ou `active=false`, then seuls les comptes actifs, ou seuls les désactivés. Sans `active`, les deux.
12. **Boutique.** Given `storeId` d'une boutique du tenant, then seuls les utilisateurs qui y sont rattachés, que la boutique soit active ou non. Chaque élément garde tous ses `storeIds`, pas seulement celui du filtre.
13. **Combinaison.** Given plusieurs critères, then un utilisateur doit les satisfaire tous.
14. **Aucun résultat.** Then 200 avec `items` vide.
15. **Boutique inconnue ou d'un autre tenant.** Given un `storeId` qui n'existe pas, ou qui appartient au tenant B, when A filtre dessus, then 200 avec `items` vide et `totalElements` 0. Les deux réponses sont identiques : ni 404, ni 403, ni indice d'existence.
16. **Isolation.** Given un e-mail présent seulement chez B, when A le cherche avec n'importe quelle combinaison de filtres, then aucun résultat.
17. **Valeurs invalides.** 400 `VALIDATION_FAILED`, sans la valeur reçue, pour :

    | Cas | Message |
    |---|---|
    | `role` hors liste, en minuscules ou vide | `role: unknown value` |
    | `active` autre que exactement `true` ou `false` (dont `TRUE`, `1`, vide) | `active: unknown value` |
    | `storeId` qui n'est pas un UUID, ou vide | `storeId: must be a valid UUID` |
    | `q` avec un caractère de contrôle | `q: must be readable text` |
    | `q` de plus de 200 caractères | `q: must be at most 200 characters` |
    | `page` négative, trop grande ou non numérique | `page: must be between 0 and 1000000` |
    | `size` hors de 1 à 100 ou non numérique | `size: must be between 1 and 100` |

### Pagination des utilisateurs

18. **Sans pagination (exception temporaire).** Given ni `page` ni `size`, then toute la liste filtrée est renvoyée, même au-delà de 100 éléments, avec `page` = 0, `size` = nombre d'éléments renvoyés et `totalElements` = ce même nombre. Liste vide : `size` = 0.
19. **Paginé.** Given `page` ou `size` présent, then la réponse est paginée. Le paramètre absent prend sa valeur par défaut (`page` = 0, `size` = 20). `size` vaut la taille demandée ou par défaut, même si la page contient moins d'éléments. `totalElements` compte tous les résultats filtrés.
20. **Paramètre vide.** Given `page=` ou `size=` sans valeur, then le paramètre compte comme présent (réponse paginée) et prend sa valeur par défaut.
21. **Au-delà de la fin.** Then 200, `items` vide, `totalElements` inchangé.
22. **Ordre.** Dans les deux modes, les utilisateurs sont triés par date de création croissante, puis par identifiant. Le propriétaire, créé à l'inscription, est donc en tête de la première page quand il satisfait les filtres. Il n'est pas ajouté quand les filtres l'excluent. Les pages se suivent sans doublon ni oubli tant que la liste ne change pas.

### Accès

23. **Refus.** Sans authentification : 401 `TENANT_NOT_RESOLVED`. Utilisateurs : `MANAGER` et `STAFF` reçoivent 403 `ACCESS_DENIED`, quels que soient les paramètres. Produits : `STAFF` reçoit 403.
24. **État de l'organisation.** Inchangé : la liste des produits exige une organisation `ACTIVE` (409 `ORGANIZATION_<STATE>`), la liste des utilisateurs répond quel que soit l'état.

## Règles métier

- Le tenant vient uniquement de l'authentification. Aucun paramètre ne permet d'en sortir.
- Un filtre ne fait que restreindre la liste du tenant. Il ne modifie rien.
- `storeId` désigne un rattachement enregistré, pas un droit d'accès : un `MANAGER` accède à toutes les boutiques sans apparaître sous celles auxquelles il n'est pas rattaché.
- `storeId` est un critère de recherche. Il ne sélectionne pas de boutique courante, et `X-Store-Id` reste ignoré.
- Aucun message d'erreur ne reprend une valeur reçue dans la requête.
- Les éléments restent `{userId, email, role, active, storeIds}`.

## Endpoints

| Endpoint | Accès | Succès | Erreurs |
|---|---|---|---|
| `GET /api/products?unit=&q=&status=&page=&size=` | `OWNER`, `MANAGER` | 200 `{items, page, size, totalElements}` | 400, 401, 403, 409 `ORGANIZATION_<STATE>` |
| `GET /api/users?q=&role=&active=&storeId=&page=&size=` | `OWNER` | 200 `{items, page, size, totalElements}` | 400, 401, 403 |

- Tous les paramètres sont facultatifs. Dans l'URL ci-dessus, la forme `x=` liste les noms acceptés : le front n'envoie pas un filtre qu'il n'utilise pas (un `role=` vide est refusé).
- `unit` : `PIECE`, `BAG`, `BOX`, `KG`, `LITRE`, `METRE`, écriture exacte.
- Un paramètre de filtre répété (`role=STAFF&role=MANAGER`) n'est pas un choix multiple et doit donner 400. Pour `q`, aucun comportement n'est garanti.
- Codes d'erreur : aucun nouveau. Tout paramètre invalide donne 400 `VALIDATION_FAILED`.
- Ordre des contrôles : 401, 403, 400, puis état de l'organisation (produits). Si plusieurs paramètres sont invalides, un seul est signalé, sans ordre garanti.

## Exception temporaire à la pagination

- `CLAUDE.md` impose de paginer toute liste. `GET /api/users` y déroge quand `page` et `size` sont tous deux absents, parce que le front actuel lit la liste entière.
- En mode sans pagination, `size` peut valoir 0 ou dépasser 100 : le front ne doit pas le renvoyer comme paramètre.
- **Fin de l'exception :** quand le front confirme que tous ses écrans envoient `page` ou `size` (y compris les listes de choix, qui devront parcourir les pages ou utiliser les filtres), un ticket de suivi la retire. L'absence des deux paramètres vaudra alors `page=0`, `size=20`, comme partout.
- L'exception est notée dans `CLAUDE.md` à la livraison de LIST-1, puis retirée par le ticket de suivi.

## Hors périmètre

- Choix du tri, choix multiple dans un filtre, compteurs par rôle ou par état.
- Recherche sur autre chose que l'e-mail (les utilisateurs n'ont pas de nom).
- Ouverture de la liste des utilisateurs au `MANAGER`.
- Détachement d'une boutique, changement des éléments renvoyés.
- Suppression de l'exception de pagination (ticket de suivi).
- Écrans front.

## Points laissés à l'Architecte

- Moyen d'ignorer les accents dans `identity` : `catalog.search_key` appartient au schéma `catalog`. Les e-mails étant en ASCII minuscule, seul `q` a besoin d'être normalisé, avec le même résultat que pour les produits.
- Lecture des paramètres : présence de `page` et `size` (y compris vides), paramètres répétés, `storeId` lu à la main pour garder le message ci-dessus.
- Le filtre `unit` doit s'appliquer à la recherche avec et sans `q`, et au comptage.
- Index éventuels.

## Definition of Done

- Les critères 1 à 24 sont couverts par des tests (handlers, contrôleurs, et `*IT` PostgreSQL pour les filtres, la recherche, le comptage, le tri et l'isolation de deux tenants), lancés et verts, `*IT` compris.
- Le test de bout en bout existant sur `GET /api/users` sans paramètre passe sans changement de sa lecture de `items`.
- La collection Postman couvre le filtre `unit`, les filtres utilisateurs, les deux modes de pagination, un `storeId` d'un autre tenant et une valeur invalide.
- `CLAUDE.md` décrit les nouveaux paramètres et l'exception temporaire.
- Le front est informé : nouveaux champs `page`, `size`, `totalElements`, filtres vides à ne pas envoyer, fin prévue de l'exception.

## Décisions du product owner

Les recommandations du BA sont acceptées.

- **Q1 :** « les utilisateurs d'une boutique » sont ceux qui y sont rattachés. L'écran l'intitule « rattachés à ».
- **Q2 :** sans pagination, `size` est le nombre d'éléments renvoyés et `page` vaut 0.
- **Q3 :** l'exception prend fin sur confirmation du front, avec un ticket de suivi créé dès maintenant.
- **Choix du BA confirmés :** un `page=` ou `size=` vide active la pagination ; `q` est limité à 200 caractères ; `storeId` vaut aussi pour une boutique inactive.

---

## Validation Architecte (LIST-1)

**Verdict : VALIDÉ.** Aucun critère d'acceptation n'est à modifier et aucune décision du product owner n'est requise. Les points laissés à l'Architecte sont tranchés ci-dessous.

Vérification faite par lecture du code et inspection du bytecode de `spring-web` 7.0.8. Aucun build ni test n'a été lancé, aucun fichier n'a été modifié.

Les chemins sont relatifs à `/Users/khazim/Documents/quine-erp`.

### Décisions

**1. Accents sur `q` (identity) : normalisation en Java, sans migration**
- Les e-mails étant en ASCII minuscule, la colonne n'a rien à normaliser. Seul `q` est replié, dans l'adaptateur de persistance.
- Reproduire exactement `catalog.search_key` (`catalog/V2`), dans cet ordre :
  - NFD ;
  - suppression de `[\u0300-\u036f]` ;
  - `toLowerCase(Locale.ROOT)` ;
  - `œ` vers `oe`, `æ` vers `ae`, `ß` vers `ss` ;
  - `ø`, `đ`, `ł` vers `o`, `d`, `l` ;
  - U+00A0, U+202F, U+2007 vers une espace.
- La recherche est `cb.greaterThan(cb.locate(root.get("email"), key), 0)`. `%` et `_` restent littéraux.
- **Piège :** si la clé repliée est vide (`q` fait de diacritiques seuls), retourner une page vide sans requête. `locate('', email)` vaut 1 et renverrait tout le monde, contre le critère 9.
- Écarté : copier la fonction SQL dans le schéma `identity` (une migration et du SQL natif pour le même résultat).

**2. Lecture des paramètres : tout en `String`, `required = false`, sans `defaultValue` côté users**
- **Présence de `page` et `size` :** Spring remplace `""` par le défaut seulement si un `defaultValue` est déclaré. Sans lui, `page=` arrive comme `""` et l'absence comme `null`. Paginé si `page != null || size != null` ; ensuite `null` ou `""` prennent 0 ou 20 (critères 19 et 20).
- **Paramètres répétés :** Spring passe un `String[]`, converti en `"STAFF,MANAGER"`. Cette valeur est refusée naturellement par `role`, `active`, `storeId`, `unit`, `status`, `page` et `size`. Aucun code dédié, mais des tests obligatoires (la conversion n'a pas été exécutée ici). `q` répété cherche `a,b`, ce que le ticket autorise.
- **`storeId` :** ne pas le typer `UUID`, car `storeId=` deviendrait `null`, donc aucun filtre. Le lire à la main, et ne pas se contenter de `UUID.fromString`, qui accepte `1-1-1-1-1`. Exiger `uuid.toString().equalsIgnoreCase(value)`.
- **`active` :** comparer exactement à `"true"` et `"false"`. La conversion `Boolean` de Spring accepterait `TRUE` et `1`.
- **`role` et `unit` :** comparer au `name()` et lever `InvalidQueryParameterException("role: unknown value" / "unit: unknown value")`. **Ne pas** utiliser `UnitOfMeasure.parse` (422) ni `Role.parseAssignable` (422, et exclut `OWNER`).
- **`q` :** déplacer la méthode privée `text()` de `ProductController` vers `web-shared` (`QueryParameters.text`), utilisée par `catalog` et `identity`, avec les mêmes messages. Ne pas toucher à `organization`.
- **Précision sur le critère 17 :** comme pour les produits, `q` est d'abord `strip()`. Une tabulation ou un saut de ligne en bordure est retiré et non refusé. Les contrôles de longueur et de caractères portent sur le texte restant.

**3. Filtre `unit` : le même schéma que `status`**
- L'adaptateur transforme `null` en liste de toutes les unités.
- Sans `q` : `findByTenantIdAndStatusInAndUnitIn`, dont le comptage est dérivé automatiquement.
- Avec `q` : ajouter `and p.unit in (:units)` dans la constante `SEARCH`, partagée par `value` et `countQuery`. Les deux sont ainsi couvertes.

**4. Filtres utilisateurs : une `Specification`**
- `SpringDataUserRepository` étend aussi `JpaSpecificationExecutor<UserEntity>`.
- Le prédicat `tenantId` est toujours présent ; les autres sont ajoutés seulement s'ils sont demandés. Cela évite le JPQL `:x is null or ...`, fragile sous PostgreSQL avec des paramètres nuls.
- `storeId` : sous-requête `exists` sur `StoreMembershipEntity` avec `tenantId`, `userId = root.id` et `storeId`.
- Ne pas appeler `StoreDirectory`. Une boutique inconnue ou d'un autre tenant donne naturellement une page vide, et une boutique inactive fonctionne (critères 12 et 15).

**5. Index : aucun, donc aucune migration**
- `ix_users_tenant_id`, `ix_store_memberships_tenant_store` et `uk_store_memberships_user_store` couvrent les accès aux utilisateurs.
- `uk_products_tenant_sku` couvre le tenant et le tri par SKU. `unit` est trop peu sélectif, et `strpos` n'utiliserait pas un index B-tree.

**6. Place de l'exception de pagination**
- **Présentation :** décide, en construisant `paging = null` si les deux paramètres sont absents.
- **Application :** `ListUsersQuery.paging` est nullable, et `null` signifie « tout ».
- **Infrastructure :** si `null`, `findAll(spec, sort)` puis `page = 0`, `size = total = items.size()`. Sinon `findAll(spec, PageRequest.of(page, size, sort))`.
- Le tri est `Sort.by("createdAt", "id")` dans les deux cas.
- Le ticket de suivi n'aura que ces deux branches à retirer.

### Consignes par fichier

**web-shared**
- `web-shared/src/main/java/com/zim/shared/web/QueryParameters.java` : ajouter `static String text(String value)`, qui retourne `null` si absent ou blanc, avec la limite de 200.

**catalog** (sous `catalog/src/main/java/com/zim/catalog/`)
- `presentation/rest/ProductController.java` : ajouter `@RequestParam(name = "unit", required = false) String unit` et son parseur ; utiliser `QueryParameters.text`.
- `application/query/ListProductsQuery.java` : ajouter `UnitOfMeasure unit` (nullable) après `status`.
- `application/port/ProductReader.java`, `application/handler/ListProductsHandler.java` et `infrastructure/persistence/adapteur/ProductReaderAdapter.java` : propager `unit`.
- `infrastructure/persistence/repository/SpringDataProductRepository.java` : voir la décision 3.

**identity** (sous `identity/src/main/java/com/zim/identity/`)
- Nouveau `application/query/ListUsersQuery.java` : `(TenantId tenantId, String text, Role role, Boolean active, StoreId storeId, Paging paging)`, avec `record Paging(int page, int size)` imbriqué.
- Nouveau `application/result/UserPage.java` : `(List<TenantUserResult> items, int page, int size, long totalElements)`.
- `application/port/TenantUserReader.java` : `UserPage find(ListUsersQuery query)` remplace `findByTenant`.
- `application/handler/ListUsersHandler.java` : `UserPage handle(ListUsersQuery)`. Pas de `TenantActivity` (critère 24).
- `infrastructure/persistence/adapteur/TenantUserReaderAdapter.java` : repli de `q`, `Specification`, tri, pagination. Le repli peut être une petite classe dans le même paquet, testable seule.
- `infrastructure/persistence/repository/SpringDataStoreMembershipRepository.java` : `findByTenantIdAndUserIdInOrderByAttachedAtAscIdAsc`, pour ne charger que les rattachements des utilisateurs retournés. La requête n'est **pas** filtrée par `storeId`, car chaque élément garde tous ses `storeIds`. Retirer l'ancienne méthode si elle n'a plus d'appelant.
- `presentation/rest/UserController.java` : six `@RequestParam`, avec `page` de 0 à 1 000 000 et `size` de 1 à 100.
- `presentation/rest/response/UserListResponse.java` : ajouter `page`, `size`, `totalElements`, construits depuis `UserPage`.
- `IdentityConfiguration` et `SecurityConfiguration` : **aucun changement** (`GET /api/users` tombe déjà sous `anyRequest().hasRole(OWNER)`, les produits sont déjà ouverts à `OWNER` et `MANAGER`). Aucun nouvel advice.

**Documentation**
- `CLAUDE.md` : décrire `unit` et les paramètres de `/api/users`, et noter l'exception temporaire dans la section « Lists ».
- `docs/postman/quine-erp-organization.postman_collection.json` : les cas du Definition of Done. La requête « List users » sans paramètre reste valable telle quelle.

### Tests requis

**Existants à adapter** (signatures changées)
- `InMemoryCatalog` (filtrer aussi par unité), `ProductControllerTest`, `ProductHandlersTest`, `ProductPersistenceIT`.

**catalog**
- `ProductControllerTest` :
  - `unit` valide transmis à la requête ;
  - `TONNE`, `bag`, vide et répété donnent 400 avec `unit: unknown value` ;
  - la valeur reçue n'apparaît pas dans la réponse.
- `ProductHandlersTest` : transmission du filtre.
- `ProductPersistenceIT` :
  - `unit` avec et sans `q` ;
  - combiné avec `status` ;
  - `totalElements` avec `size = 1`, pour forcer la requête de comptage ;
  - unité présente seulement chez B.

**web-shared**
- `QueryParametersTest` : absent, blanc, `strip`, caractère de contrôle, 200 et 201 caractères.

**identity**
- Nouveau `UserControllerTest` (il n'en existe aucun), en `@WebMvcTest`, important `UserController`, `IdentityApiExceptionHandler` et `WebSharedConfiguration` :
  - chaque ligne du tableau du critère 17, avec le message exact et sans écho ;
  - `storeId=1-1-1-1-1` refusé ;
  - chaque filtre répété ;
  - aucun paramètre, `page=`, `size=`, `page` seul et `size` seul, en vérifiant le `paging` transmis ;
  - `X-Store-Id` ignoré ;
  - forme de la réponse.
- Nouveau `ListUsersHandlerTest` : délégation au port.
- Nouveau test unitaire du repli : les mêmes cas que `ProductPersistenceIT.shouldFoldLettersAndUnbreakableSpaces`, plus `DÏOP` et les diacritiques seuls.
- Nouveau `TenantUserReaderAdapterIT`, avec deux tenants :
  - `q` (`%`, `_`, diacritiques seuls), `role`, `active` (désactiver par `updateActive`, la colonne n'étant pas insérable) ;
  - `storeId` propre, inconnu et d'un autre tenant, `storeIds` complets ;
  - combinaisons de filtres ;
  - ordre avec `createdAt` identiques (départage par id, sans le comparer avec `UUID.compareTo` de Java) ;
  - pages successives sans doublon, page au-delà de la fin, comptage ;
  - mode non paginé avec plus de 100 utilisateurs, et liste vide avec `size = 0` ;
  - e-mail présent seulement chez B.

**bootstrap**
- `AuthenticationEndToEndIT` : l'existant doit passer sans changement. Ajouter un `manager` recevant 403 sur `/api/users?role=x`, qui prouve que le 403 précède le 400 (critère 23).

**Exécution**
- `mvn -pl bootstrap -am clean install`, puis les `*IT` explicitement avec `-Dtest=...` (Docker requis), comme l'indique `CLAUDE.md`.

### Risques acceptés
- La règle de repli existe en deux endroits (SQL dans `catalog`, Java dans `identity`). Le test unitaire la fige, et un commentaire croisé est conseillé côté Java.
- Le mode non paginé reste non borné, comme aujourd'hui. La clause `IN` sur les rattachements ne poserait problème qu'à des dizaines de milliers d'utilisateurs dans un même tenant.

### À soumettre au product owner
Rien.
