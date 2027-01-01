# CUS-1 : Créer, lister et consulter les clients d'un tenant

- **Statut :** rédigé par le BA. Les décisions PO Q1 à Q10 de `customer-supplier-overview.md` sont acceptées (option A). QA et QB sont tranchées (voir « Décisions du product owner »). Validé par l'Architecte, prêt à développer.
- **Workflow :** BA → Architecte → Développeur → Lead Developer.
- **Sources :** `customer-supplier-overview.md`, `CLAUDE.md`, `catalog-C1.md`, `catalog-C2.md`, `list-1.md`, code de `catalog/`.

## Titre

Créer, lister et consulter les clients d'un tenant

## Contexte / Pourquoi

Une entreprise veut savoir à qui elle vend, retrouver vite un client et ne pas le saisir deux fois. Les ventes à crédit, les contacts et l'accès à la caisse s'appuieront sur cette fiche. Le module `customer` est aujourd'hui vide.

La fiche est commune à toutes les boutiques du tenant (Q1). Elle ne porte ni solde, ni achats, ni dette.

## Acteur(s)

- `OWNER` et `MANAGER` : créent, listent et consultent les clients.
- `STAFF` : aucun accès dans CUS-1 (l'accès caisse est CUS-4).
- Plateforme : aucun accès.

## User stories

- En tant qu'`OWNER` ou `MANAGER`, je veux enregistrer un client, afin que toutes mes boutiques le reconnaissent.
- En tant qu'`OWNER` ou `MANAGER`, je veux qu'un même numéro de téléphone ne désigne qu'un seul client, afin d'éviter les doublons.
- En tant qu'`OWNER` ou `MANAGER`, je veux chercher un client par nom, code, téléphone ou e-mail et filtrer par statut, type et ville, afin de le retrouver vite.
- En tant qu'`OWNER` ou `MANAGER`, je veux consulter une fiche, afin de vérifier les coordonnées d'un client.

## Critères d'acceptation

### Création

1. **Nominal.** Given un `OWNER` d'une organisation `ACTIVE`, when il crée un client avec un nom seul, then 201 : le client est `ACTIVE`, de type `INDIVIDUAL`, avec un code généré, `version` = 0, et il est consultable.
2. **Fiche complète.** Given un type `COMPANY` et tous les champs valides, then 201 et chaque valeur est renvoyée sous sa forme normalisée.
3. **Manager.** Given un `MANAGER`, rattaché ou non à une boutique, then même résultat. `X-Store-Id` est sans effet.
4. **Auteur.** Given une création réussie, then l'utilisateur créateur et la date sont enregistrés. La date est renvoyée, pas l'auteur.
5. **Champs facultatifs vides.** Given un champ facultatif absent, `null` ou blanc (code, téléphone, e-mail, adresse, ville, identifiant fiscal, note), then il est traité comme absent (`null` dans la réponse). Un code absent est généré. Un `type` absent ou `null` vaut `INDIVIDUAL`.
6. **Nom absent ou trop long.** Given un nom absent ou blanc, ou un champ dépassant sa longueur, then 400 `VALIDATION_FAILED` et rien n'est créé.
7. **Valeurs refusées.** Given une valeur au format interdit, then 422 avec le code du champ (voir « Données ») et rien n'est créé. Un `type` vide ou hors liste donne 422 `INVALID_CUSTOMER_TYPE`.
8. **Entrée ignorée.** Given un corps contenant `tenantId`, `customerId`, `status`, `createdBy`, `createdAt` ou `version`, then ces valeurs n'ont aucun effet.
9. **Noms et e-mails identiques.** Given deux clients avec le même nom, le même e-mail ou le même identifiant fiscal, mais sans téléphone ni code en commun, then les deux sont acceptés.

### Code client

10. **Code généré.** Given un tenant sans client, when il crée deux clients sans code, then `CLI-000001` puis `CLI-000002` (en l'absence d'échec intermédiaire).
11. **Numérotation par tenant.** Given A a des clients, when B crée son premier client sans code, then `CLI-000001`.
12. **Code saisi.** Given `"  gros-12 "`, then il est enregistré `GROS-12`.
13. **Code en double.** Given `GROS-12` existe dans le tenant, when on crée `gros-12`, then 409 `CUSTOMER_CODE_ALREADY_EXISTS`.
14. **Préfixe réservé.** Given un code saisi commençant par `CLI-`, quelle que soit la casse, then 422 `RESERVED_CUSTOMER_CODE`.
15. **Créations simultanées sans code.** Given des créations concurrentes dans un tenant, then toutes réussissent avec des codes différents. La génération ne provoque jamais d'erreur pour l'utilisateur.
16. **Créations simultanées avec le même code saisi.** Then une seule réussit, les autres reçoivent 409 `CUSTOMER_CODE_ALREADY_EXISTS`.

### Téléphone

17. **Normalisation.** Given `+221 77 123-45.67`, `00221 (77) 123 45 67` ou `+221771234567`, then la valeur enregistrée et renvoyée est `+221771234567`.
18. **Doublon.** Given un client avec `+221771234567`, when on en crée un autre avec `00221 77 123 45 67`, then 409 `CUSTOMER_PHONE_ALREADY_EXISTS`, quel que soit le type des deux fiches.
19. **Sans indicatif.** Given `77 123 45 67`, then 422 `INVALID_PHONE`.
20. **Sans téléphone.** Given plusieurs clients sans téléphone, then tous sont acceptés.
21. **Créations simultanées.** Given deux créations concurrentes avec le même numéro, écrit différemment ou non, then une seule réussit, l'autre reçoit 409 `CUSTOMER_PHONE_ALREADY_EXISTS`.
22. **Même téléphone ou code chez deux tenants.** Then les deux créations réussissent, et aucune réponse ne révèle la fiche de l'autre tenant.

### Liste, recherche et filtres

23. **Liste.** Given des clients chez A et B, when A liste, then seuls ceux de A, triés par nom (sans tenir compte de la casse ni des accents) puis par code, avec `{items, page, size, totalElements}`.
24. **Recherche texte.** Given `q=diop`, then les clients dont le nom, le code, l'e-mail ou le téléphone contient ce texte, sans tenir compte de la casse ni des accents (`q=DÏOP` trouve « Awa Diop »).
25. **Recherche par téléphone.** Given un `q` composé uniquement de chiffres, de séparateurs autorisés et éventuellement d'un `+` initial, then il est aussi comparé, sans les séparateurs, au téléphone : `77 123 45 67` et `00221 77 123` trouvent `+221771234567`. Un seul zéro initial est ignoré pour cette comparaison (`06 12 34 56 78` trouve `+33612345678`). Un `q` sans aucun chiffre ne correspond à aucun téléphone.
26. **Caractères ordinaires.** Given `q` contenant `%` ou `_`, then ils sont cherchés tels quels.
27. **`q` blanc ou absent.** Then aucun filtre sur le texte. Un `q` réduit à des signes diacritiques donne une page vide.
28. **Statut et type.** Given `status=ACTIVE|INACTIVE` ou `type=INDIVIDUAL|COMPANY`, then seuls les clients correspondants. Sans filtre, tous. En CUS-1, `status=INACTIVE` donne une page vide.
29. **Ville.** Given `city=thies`, then les clients dont la ville est égale à « Thiès », sans tenir compte de la casse, des accents ni des espaces de bord. C'est une égalité, pas une recherche partielle. `city` blanc vaut absent.
30. **Combinaison.** Given plusieurs critères, then tous s'appliquent. `totalElements` compte tous les résultats filtrés.
31. **Aucun résultat ou page au-delà de la fin.** Then 200 avec `items` vide.
32. **Paramètre invalide.** 400 `VALIDATION_FAILED`, sans reprendre la valeur reçue :

| Cas | Message |
|---|---|
| `status` inconnu, en minuscules ou vide | `status: unknown value` |
| `type` inconnu, en minuscules ou vide | `type: unknown value` |
| `q` ou `city` avec un caractère de contrôle | `q: must be readable text`, `city: must be readable text` |
| `q` de plus de 200 caractères | `q: must be at most 200 characters` |
| `city` de plus de 100 caractères | `city: must be at most 100 characters` |
| `page` négative, supérieure à 1 000 000 ou non numérique | `page: must be between 0 and 1000000` |
| `size` hors de 1 à 100 ou non numérique | `size: must be between 1 and 100` |

Par défaut : `page=0`, `size=20`. Un `status` ou un `type` répété donne 400. Pour `q` et `city` répétés, aucun comportement n'est garanti.

### Consultation, accès et état

33. **Détail.** Given un client du tenant, then 200 avec sa fiche, de même forme que la réponse de création.
34. **Isolation.** Given un client de B, when A le consulte, then 404 `CUSTOMER_NOT_FOUND`, identique (hors `timestamp`) à un identifiant inconnu.
35. **Recherche isolée.** Given un nom, code, téléphone, e-mail ou ville présent seulement chez B, when A le cherche, then aucun résultat.
36. **Non authentifié ou jeton plateforme.** Then 401 `TENANT_NOT_RESOLVED`.
37. **`STAFF`.** Then 403 `ACCESS_DENIED` sur les trois endpoints, quels que soient les paramètres.
38. **Organisation non `ACTIVE`.** Given une demande valide, then 409 `ORGANIZATION_<STATE>` (en attente, suspendue, rejetée, close), lectures comprises, et rien n'est écrit.
39. **Réintégration.** Given une organisation suspendue puis réintégrée, then les clients sont de nouveau accessibles, inchangés.

## Règles métier

- Un client appartient à un seul tenant, pour toujours, et n'appartient à aucune boutique.
- Le nom est obligatoire et n'est pas unique.
- Le code est obligatoire, unique par tenant (inactifs compris), immuable et jamais réattribué.
- Le préfixe `CLI-` est réservé aux codes générés.
- La numérotation est propre à chaque tenant et toujours croissante. Des trous sont permis (un échec peut consommer un numéro).
- Le téléphone est facultatif. Renseigné, il est unique par tenant, inactifs compris.
- Un client naît `ACTIVE`. Aucune action de CUS-1 ne change son statut.
- Aucun client n'est supprimé physiquement.
- La fiche ne porte aucun solde ni aucune donnée d'activité.
- Tout client enregistre sa date de création et son créateur.
- Les clients ne sont accessibles que pour une organisation `ACTIVE`.
- Les données personnelles (nom, téléphone, e-mail, adresse, identifiant fiscal, note) ne sont ni journalisées, ni reprises dans un message d'erreur.
- La création est un fait métier (`CustomerCreated` : tenant, client, code, type), sans donnée personnelle.

## Données

Les longueurs sont mesurées sur la valeur **reçue**, avant nettoyage (dépassement : 400). Les espaces de bord sont retirés avant enregistrement. Aucun champ n'accepte de caractère de contrôle (la note accepte retour à la ligne et tabulation) ni de caractère Unicode incomplet.

| Champ | Obligatoire | Maximum | Format et normalisation | Code 422 |
|---|---|---|---|---|
| `code` | Non (généré) | 30 | Lettres A-Z, chiffres, `-` `_` `.` `/`, commence par une lettre ou un chiffre, sans espace ; mis en majuscules après contrôle | `INVALID_CUSTOMER_CODE`, `RESERVED_CUSTOMER_CODE` |
| `type` | Non (`INDIVIDUAL`) | - | `INDIVIDUAL` ou `COMPANY`, écriture exacte | `INVALID_CUSTOMER_TYPE` |
| `name` | Oui | 200 | Nom complet ou raison sociale, casse conservée | `INVALID_CUSTOMER_NAME` |
| `phone` | Non | 30 | Voir ci-dessous | `INVALID_PHONE` |
| `email` | Non | 254 | Mêmes règles que l'e-mail des utilisateurs : ASCII, forme `a@b.c`, mis en minuscules | `INVALID_EMAIL` |
| `address` | Non | 250 | Texte libre, une ligne | `INVALID_ADDRESS` |
| `city` | Non | 100 | Texte libre, casse et accents conservés | `INVALID_CITY` |
| `taxIdentifier` | Non | 50 | Texte libre (NINEA ou autre), sans contrôle par pays. Accepté pour les deux types | `INVALID_TAX_IDENTIFIER` |
| `note` | Non | 1000 | Texte libre. Elle sera visible des vendeurs (CUS-4) : l'écran doit le signaler | `INVALID_CUSTOMER_NOTE` |
| `status` | Automatique | - | `ACTIVE`, `INACTIVE` | - |
| `createdAt`, `createdBy`, `version` | Automatiques | - | `createdBy` n'est pas renvoyé | - |

**Code généré :** `CLI-` suivi du numéro sur 6 chiffres au moins (`CLI-000001`, puis au-delà de 999999 un chiffre de plus).

**Téléphone : normalisation et comparaison**

1. Retirer les séparateurs : espaces (insécables comprises), `.`, `-`, `(`, `)`.
2. Remplacer un `00` initial par `+`.
3. Le résultat doit être `+`, un chiffre de 1 à 9, puis des chiffres : 8 à 15 chiffres au total.
4. Sont refusés : un numéro sans indicatif, la forme `+33 (0)6…` (le `(0)`), les lettres, les extensions, deux numéros dans le champ, les chiffres non ASCII.

La valeur normalisée est la seule enregistrée, renvoyée et comparée (égalité stricte). La mise en forme à l'écran relève du front. La validité du numéro auprès d'un opérateur n'est pas vérifiée.

## Endpoints

Tous **tenant-scoped**, `OWNER` et `MANAGER`. `X-Store-Id` est ignoré. Aucune requête ne porte de `tenantId` et aucune réponse ne le renvoie.

| Endpoint | Succès | Erreurs propres |
|---|---|---|
| `POST /api/customers` | 201, client | 409 `CUSTOMER_CODE_ALREADY_EXISTS`, `CUSTOMER_PHONE_ALREADY_EXISTS` ; 422 (codes du tableau « Données ») |
| `GET /api/customers?q=&status=&type=&city=&page=&size=` | 200 `{items, page, size, totalElements}` | 400 `VALIDATION_FAILED` |
| `GET /api/customers/{customerId}` | 200, client | 404 `CUSTOMER_NOT_FOUND` |

- **Client (création, détail, éléments de liste) :** `{customerId, code, type, name, phone, email, address, city, taxIdentifier, note, status, createdAt, version}`.
- `version` est exposée dès maintenant, selon la convention des ressources modifiables (CUS-2).
- **Erreurs communes :** 400 `VALIDATION_FAILED` ; 401 `TENANT_NOT_RESOLVED` ; 403 `ACCESS_DENIED` ; 409 `ORGANIZATION_<STATE>`, `CONCURRENT_MODIFICATION`, `DATA_INTEGRITY_VIOLATION`.
- **Ordre des contrôles :** 401, 403, 400, puis 404, 422, état de l'organisation, unicité. Si le code et le téléphone sont tous deux pris, un seul est signalé, le code en priorité hors concurrence.

## Hors périmètre

- Modification, désactivation, réactivation (CUS-2).
- Contacts (CUS-3).
- Accès `STAFF`, création rapide à la caisse, boutique de création (CUS-4).
- Import et export (CUS-5).
- Plafond, délai de paiement, blocage du crédit (CUS-6).
- Solde, reprise de dettes, historique, dernière vente, relances (CUS-7 à CUS-10). La colonne « dernière vente » du front n'est pas livrée.
- Fusion de doublons, anonymisation, liste des villes, choix du tri, pays, prix par catégorie de client.
- Lien avec un fournisseur (Q7 : fiches indépendantes).
- Écrans front (`quine-erp-front`).

## Précautions pour les tickets suivants

- **CUS-2 :** le code reste immuable. Changer ou retirer un téléphone libère l'ancien numéro. Désactiver ne le libère pas.
- **CUS-4 :** « nom et téléphone obligatoires » serait une règle de la route de caisse, pas de la fiche : le téléphone reste facultatif dans le domaine. La boutique de création sera un ajout, vide pour les clients créés en CUS-1.
- **CUS-5 :** l'import applique les mêmes normalisations de code et de téléphone. Il devra reconnaître un code `CLI-` existant (ligne ignorée) sans permettre d'en créer un.
- **CUS-3 et SUP-1 :** même règle de format du téléphone. L'unicité des numéros de contacts ou de fournisseurs sera décidée dans ces tickets.

## Points laissés à l'Architecte

- **Génération du code :** compteur par tenant sûr en concurrence (AC 10, 11, 15), sans échec visible. La reprise sur collision n'est pas une réponse acceptable si elle peut faire échouer la requête.
- **Unicité sous concurrence :** contraintes en base sur (tenant, code) et (tenant, téléphone renseigné), chacune traduite vers son code d'erreur.
- **Créateur :** les modules métier n'ont aujourd'hui que le tenant et la boutique. Il faut un accès à l'utilisateur courant, sans dépendance de `customer` vers `identity`, et sans clé étrangère entre schémas.
- **État de l'organisation :** port propre à `customer`, sur le modèle de `catalog`.
- **Recherche sans accents :** `catalog.search_key` appartient au schéma `catalog` et `SearchKey` à `identity`. Décider entre copie et mutualisation, avec le même résultat partout. Même question pour le tri par nom et le filtre ville.
- **Règles de texte et e-mail :** `TextRules` et `Email` sont dans des modules que `customer` ne peut pas utiliser.
- **Socle :** remplacer `customer/src/main/java/com/zim/quine/Main.java` par le paquet `com.zim.customer`, interdire les dépendances vers les autres modules métier, câbler dans `bootstrap` (configuration, persistance, schéma et Flyway `customer`, routes et rôles).

## Definition of Done

- Les critères 1 à 39 sont couverts par des tests (domaine, handlers, contrôleur, `*IT` PostgreSQL), lancés et verts, `*IT` compris.
- `*IT` : unicité du code et du téléphone par tenant, créations concurrentes (AC 15, 16, 21), recherche et filtres, tri, comptage, pagination, isolation de deux tenants. Le test cross-store n'est pas requis (agrégat tenant).
- Bout en bout dans `bootstrap` : `OWNER` et `MANAGER` autorisés, `STAFF` 403, organisation non active.
- Garde des contraintes de DTO pour le module.
- Collection Postman (dossier « Customers », sans identifiants secrets) et `CLAUDE.md` à jour.
- Front informé : format du téléphone attendu, codes d'erreur, absence de « dernière vente ».

## Questions au product owner

**QA. Accepte-t-on un numéro sans indicatif de pays (`77 123 45 67`) ?** L'organisation n'a pas de pays aujourd'hui, et la devise ne permet pas de le déduire (`XOF` et `EUR` couvrent plusieurs pays).
- **A (recommandée)** : non. L'indicatif est obligatoire ; l'écran peut le pré-remplir (`+221`). Les doublons sont détectés de façon sûre, et on pourra assouplir plus tard sans reprendre les données.
- B : oui, avec un indicatif par défaut choisi par entreprise. Cela demande un ticket préalable dans `organization`.
- C : oui, le numéro est gardé tel quel. Le même client peut alors être saisi deux fois, et la reprise sera difficile.

Conséquence de A à connaître : les fichiers importés en CUS-5 devront porter l'indicatif.

**QB. Vos codes clients actuels commencent-ils par `CLI-` ?**
- **A (recommandée)** : non, le préfixe reste réservé aux codes générés.
- B : oui. Il faut alors un autre préfixe, ou accepter la saisie de `CLI-` et faire sauter à la numérotation les codes déjà pris.

La valeur `A` de QB peut être retenue par défaut sans bloquer le développement.

## Décisions du product owner

- **QA :** l'indicatif de pays est obligatoire (option A).
- **QB :** le préfixe `CLI-` est réservé aux codes générés (option A).

---

## Validation Architecte (CUS-1)

### Verdict
**Validé, avec les précisions ci-dessous. Le développement peut commencer.** Aucun critère n'est infaisable et aucune décision du product owner ne bloque. J'ai seulement lu le code : rien n'a été modifié, compilé ni exécuté.

Ticket : `/Users/khazim/Documents/quine-erp/docs/tickets/cus-1.md`. Module : `customer`, agrégat **tenant**, trois endpoints tenant-scoped. Touche aussi `shared`, `web-shared`, `identity` et `bootstrap`.

### Problèmes trouvés (à traiter dans le développement)

1. **Fuite de données personnelles dans les journaux.** Sur une violation d'unicité, PostgreSQL renvoie `Detail: Key (tenant_id, phone)=(..., +221...)`, que Hibernate journalise. Ajouter dans `bootstrap/src/main/resources/application.yaml` la propriété `spring.datasource.hikari.data-source-properties.logServerErrorDetail: false` (pgjdbc 42.7). Le nom de la contrainte reste dans le message principal, donc la traduction en code d'erreur reste possible. À prouver par un test.
2. **Classe en double.** `customer/src/main/java/com/zim/quine/Main.java` a le même nom complet que `com.zim.quine.Main` de `bootstrap` : il doit disparaître. Les réglages de la session refusent `rm`. Si la suppression est bloquée, le Développeur ne doit pas la contourner et doit la demander à l'utilisateur.
3. **`+33 (0)6…` passerait la règle telle qu'écrite.** Après retrait des parenthèses on obtient `+3306…`, qui est conforme. Refuser `(0)` avant de retirer les parenthèses.
4. **Recherche téléphone.** `q=0` ou `q=00` donnerait un motif vide ou `+`, qui trouverait tout. Le motif doit contenir au moins un chiffre.
5. **Paramètres `null` en requête native.** Hibernate peut les lier en `bytea`. Utiliser la chaîne vide comme valeur « pas de filtre ».

### Précisions sur les critères (aucun ne change sur le fond)

- **AC 25.** Le motif téléphone se construit ainsi : retirer les séparateurs, exiger `^\+?[0-9]+$`, remplacer `00` initial par `+`, sinon retirer un seul `0` initial, exiger au moins un chiffre. Le téléphone n'est comparé que par ce motif, jamais par le texte brut (sinon `q=+` trouverait tous les numéros).
- **AC 6.** « Blanc » donne 400 pour les espaces ordinaires (`@NotBlank`). Un nom fait seulement d'espaces insécables donne 422 `INVALID_CUSTOMER_NAME`.
- **Règle « données personnelles non journalisées ».** À lire « par l'application ». Le journal du serveur PostgreSQL contient la ligne `DETAIL` lors d'une collision concurrente. En production, régler `log_error_verbosity=terse` (hors périmètre).
- **Ordre 404 puis état.** Un identifiant inconnu donne 404 même si l'organisation est suspendue, comme dans `catalog`. Conforme au ticket.

### Décisions techniques

| Sujet | Décision |
|---|---|
| Code généré | Table compteur par tenant, upsert `RETURNING` dans la transaction de création. Le verrou de ligne sérialise les créations d'un même tenant. Aucune reprise, aucun trou sur rollback. |
| Unicité | `uk_customers_tenant_code` et `uk_customers_tenant_phone` (les `NULL` restent distincts), traduites en `CUSTOMER_CODE_ALREADY_EXISTS` et `CUSTOMER_PHONE_ALREADY_EXISTS`. |
| Créateur | Dans `shared` : `com.zim.shared.actor.ActorId` (record UUID) et `CurrentActorProvider` (`ActorId currentActor()`). Implémentation `IdentityCurrentActorProvider` dans `identity/infrastructure/security`, sur `SecurityContextPrincipal.require().userId()`. Bean dans `SecurityConfiguration`. Aucune clé étrangère. |
| État de l'organisation | Port `customer.application.port.TenantActivity`, implémenté par `bootstrap/.../quine/customer/CustomerTenantActivity` (copie de `CatalogTenantActivity`). `OrganizationMustBeActiveRule` couvre déjà les quatre états. |
| Recherche sans accents | **Copie** : `customer.search_key` dans le schéma `customer`, avec un test de parité exhaustif. Aucun SQL inter-schémas. |
| Règles de texte, e-mail, téléphone | Dans `customer.domain.valueobject`. Rien dans `shared` maintenant. SUP-1, deuxième consommateur, promouvra `PhoneNumber`, `TextRules`, e-mail. |
| Paramètres de liste | `web-shared` : ajouter `QueryParameters.text(String name, String value, int max)` ; `text(value)` délègue avec `("q", 200)`. |

### Domaine (`com.zim.customer.domain`, sans framework)

- `model` : `Customer extends AggregateRoot` (`create` enregistre l'événement, `reconstitute` n'en enregistre pas), `CustomerType`, `CustomerStatus`. `createdBy` est un `ActorId`. `version` vaut 0 à la création.
- `valueobject` : `CustomerId`, `CustomerCode`, `CustomerName`, `PhoneNumber`, `EmailAddress`, `Address`, `City`, `TaxIdentifier`, `CustomerNote`, `TextRules` (package-private).
- `event` : `CustomerCreated(eventId, customerId, tenantId, code, type, occurredAt)`, type `customer.customer-created.v1`, sans donnée personnelle.
- `rule` : `CustomerCodeMustBeUniqueRule`, `CustomerPhoneMustBeUniqueRule`.
- `exception` : `InvalidValueException extends DomainException` (422 par l'advice générique).
- `repository` : `CustomerRepository` avec `add`, `findById(tenant, id)`, `existsByCode(tenant, code)`, `existsByPhone(tenant, phone)`.

**Règles de texte**
- Retirer aux deux bords tout `Character.isWhitespace || Character.isSpaceChar` (`strip()` ne retire pas l'insécable). « Vide » après retrait signifie absent.
- Refuser ensuite les caractères de contrôle (la note accepte `\n`, `\r`, `\t`) et les surrogates isolés.
- Dans les champs d'une ligne (nom, adresse, ville, identifiant fiscal), refuser aussi U+2028 et U+2029.
- `EmailAddress` : vérifier le format ASCII **avant** de mettre en minuscules (`Locale.ROOT`), maximum 254.
- `CustomerCode` : le constructeur vérifie `^[A-Za-z0-9][A-Za-z0-9._/-]{0,29}$` puis met en majuscules. `entered(raw)` refuse en plus `CLI-` (`RESERVED_CUSTOMER_CODE`). `generated(n)` fait `String.format(Locale.ROOT, "CLI-%06d", n)`. Le constructeur accepte `CLI-` pour la relecture.
- `CustomerType.parse` : `null` donne `INDIVIDUAL` ; `""` ou inconnu donne 422.
- `PhoneNumber` : retirer `isSpaceChar`, `.`, `-` ; refuser `(0)` ; retirer `(` `)` ; `00` initial devient `+` ; exiger `^\+[1-9][0-9]{7,14}$`. Ajouter `static Optional<String> searchDigits(String q)` (règle AC 25).

### Application

- `command/CreateCustomerCommand(tenantId, actorId, code, type, name, phone, email, address, city, taxIdentifier, note)`.
- `query/GetCustomerQuery`, `query/ListCustomersQuery(tenantId, text, status, type, city, page, size)`.
- `port` : `TenantActivity`, `CustomerReader`, `CustomerCodeSequence` (`long next(TenantId)`), `CustomerIdGenerator`, `EventIdGenerator`, `ClockProvider`, `DomainEventPublisher`.
- `result` : `CustomerResult` (sans `createdBy`), `CustomerPage`.
- `exception` : `CustomerNotFoundException` (`CUSTOMER_NOT_FOUND`).

**Ordre impératif dans `CreateCustomerHandler`**
1. Objets valeur, dans l'ordre code, type, nom, téléphone, e-mail, adresse, ville, identifiant fiscal, note (422).
2. `tenantActivity.requireActive`.
3. Code saisi déjà pris, puis téléphone déjà pris.
4. Seulement ensuite, allocation du numéro si le code est absent.
5. `add`, puis publication des événements.

Le pré-contrôle ne suffit pas en concurrence : la contrainte en base décide.

### Infrastructure

**Migration** `customer/src/main/resources/db/migration/customer/V1__create_customer_schema.sql` :

```sql
CREATE SCHEMA IF NOT EXISTS customer;

-- Copy of catalog.search_key (catalog V2): modules do not call each other's
-- schema. Keep both alike; a bootstrap test compares them. Changing it means
-- dropping and re-adding the generated columns.
CREATE FUNCTION customer.search_key(value text) RETURNS text
  LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
  RETURN translate(
    replace(replace(replace(
      lower(regexp_replace(normalize(value, NFD), '[\u0300-\u036f]', '', 'g')),
      'œ', 'oe'), 'æ', 'ae'), 'ß', 'ss'),
    U&'\00F8\0111\0142\00A0\202F\2007', 'odl   ');

CREATE TABLE customer.customers (
  id             UUID          NOT NULL,
  tenant_id      UUID          NOT NULL,
  code           VARCHAR(30)   COLLATE "C" NOT NULL,
  type           VARCHAR(10)   NOT NULL,
  name           VARCHAR(200)  NOT NULL,
  phone          VARCHAR(16),
  email          VARCHAR(254),
  address        VARCHAR(250),
  city           VARCHAR(100),
  tax_identifier VARCHAR(50),
  note           VARCHAR(1000),
  status         VARCHAR(10)   NOT NULL,
  created_at     TIMESTAMPTZ   NOT NULL,
  created_by     UUID          NOT NULL,
  version        BIGINT        NOT NULL,
  -- "C": the same order on every server.
  name_search    text COLLATE "C"
    GENERATED ALWAYS AS (customer.search_key(name)) STORED,
  city_search    text COLLATE "C"
    GENERATED ALWAYS AS (btrim(customer.search_key(city))) STORED,
  CONSTRAINT pk_customers PRIMARY KEY (id),
  CONSTRAINT uk_customers_tenant_code UNIQUE (tenant_id, code),
  CONSTRAINT uk_customers_tenant_phone UNIQUE (tenant_id, phone),
  CONSTRAINT ck_customers_code_format CHECK (code ~ '^[A-Z0-9][A-Z0-9._/-]{0,29}$'),
  CONSTRAINT ck_customers_type CHECK (type IN ('INDIVIDUAL','COMPANY')),
  CONSTRAINT ck_customers_status CHECK (status IN ('ACTIVE','INACTIVE')),
  CONSTRAINT ck_customers_name_not_blank CHECK (btrim(name) <> ''),
  CONSTRAINT ck_customers_phone_format CHECK (phone ~ '^\+[1-9][0-9]{7,14}$'),
  CONSTRAINT ck_customers_email_lower CHECK (email = lower(email) AND btrim(email) <> ''),
  CONSTRAINT ck_customers_optional_not_blank CHECK (
    btrim(address) <> '' AND btrim(city) <> ''
    AND btrim(tax_identifier) <> '' AND btrim(note) <> '')
);

CREATE TABLE customer.customer_code_counters (
  tenant_id   UUID   NOT NULL,
  last_number BIGINT NOT NULL,
  CONSTRAINT pk_customer_code_counters PRIMARY KEY (tenant_id),
  CONSTRAINT ck_customer_code_counters_positive CHECK (last_number > 0)
);
```

**Fichiers**
- `persistence/entity/CustomerEntity` : `@Table(schema = "customer")`, `@Version Long version`, colonnes `*_search` non mappées.
- `mapper/CustomerPersistenceMapper`, `repository/SpringDataCustomerRepository`, `adapteur/{CustomerRepositoryAdapter, CustomerReaderAdapter, CustomerCodeSequenceAdapter}`.
- `CustomerRepositoryAdapter.add` : `saveAndFlush`, puis traduction des deux noms de contrainte (modèle `ProductRepositoryAdapter.violates`).
- `CustomerCodeSequenceAdapter` : `JdbcTemplate`, qui participe à la transaction JPA :

```sql
INSERT INTO customer.customer_code_counters AS c (tenant_id, last_number)
VALUES (?, 1)
ON CONFLICT (tenant_id) DO UPDATE SET last_number = c.last_number + 1
RETURNING last_number
```

- Recherche : requête native et `countQuery` avec le même `WHERE`, `Pageable` non trié.

```sql
select c.* from customer.customers c
 where c.tenant_id = :tenantId
   and c.status in (:statuses) and c.type in (:types)
   and (:city = '' or (customer.search_key(:city) <> ''
        and c.city_search = btrim(customer.search_key(:city))))
   and (:text = '' or (customer.search_key(:text) <> '' and (
        strpos(c.name_search, customer.search_key(:text)) > 0
        or strpos(lower(c.code), customer.search_key(:text)) > 0
        or strpos(c.email, customer.search_key(:text)) > 0
        or (:digits <> '' and strpos(c.phone, :digits) > 0))))
 order by c.name_search, c.code
```

- `event/SpringDomainEventPublisher` et `configuration/CustomerConfiguration` : modèle `CatalogConfiguration` (proxy transactionnel sur `handle`). Beans préfixés (`customerEventIdGenerator`, `customerClockProvider` tronqué à la microseconde, `customerDomainEventPublisher`). Liste en lecture seule `REPEATABLE_READ`. Création en `READ_COMMITTED` explicite, dont dépend l'upsert du compteur.

### Présentation

- `presentation/rest/CustomerController` (`/api/customers`) : `POST` (201), `GET` liste, `GET /{customerId}`. `currentTenant()` puis `currentActor()` sur la création. Paramètres lus en `String`, dans l'ordre `q`, `status`, `type`, `city`, `page`, `size` (`page` au plus 1 000 000, `size` de 1 à 100).
- `request/CreateCustomerRequest` : `name` `@NotBlank @Size(max=200)` ; `@Size` sur code 30, phone 30, email 254, address 250, city 100, taxIdentifier 50, note 1000 ; `type` sans contrainte. Les champs en trop sont déjà ignorés (AC 8).
- `response/CustomerResponse`, `CustomerListResponse`.
- `exception/CustomerApiExceptionHandler` : `@RestControllerAdvice(basePackageClasses = CustomerController.class)`, `@Order(AdviceOrder.MODULE)`, uniquement `CustomerNotFoundException`.

### Socle et câblage

- `customer/pom.xml` : reprendre les dépendances de `catalog`, retirer les propriétés `source`/`target`. `bannedDependencies` : `organization`, `identity`, `catalog`, `supplier`, `inventory`, `purchasing`, `sales`, `cash`, `notification`, `reporting`, `bootstrap`.
- Ajouter `customer` aux exclusions des pom `organization`, `identity`, `catalog`.
- `bootstrap/pom.xml` : dépendance `customer`.
- `QuineApplication` : `@EntityScan`, `@EnableJpaRepositories`, `@Import` (configuration, contrôleur, advice).
- `FlywayConfiguration` : `customerFlyway` et `customerFlywayInitializer`.
- `SecurityConfiguration` : `GET /api/customers`, `/api/customers/*` et `POST /api/customers` pour `OWNER` et `MANAGER`.
- `bootstrap/Dockerfile` copie tout le dépôt : rien à changer.
- Mettre à jour `CLAUDE.md` et ajouter le dossier « Customers » à `docs/postman/quine-erp-organization.postman_collection.json`.

### Tests requis

- **Domaine** : chaque objet valeur (AC 5, 7, 12, 14, 17, 19) ; `(0)` avec et sans espaces ; chiffres non ASCII ; `searchDigits` (`0`, `00`, `+`, `06…`, `00221…`) ; code au-delà de 999999 ; code généré sous une locale à chiffres non latins ; événement sans donnée personnelle.
- **Handlers** : ordre 422, état, code, téléphone ; aucun numéro consommé si un pré-contrôle échoue ; code saisi sans appel au compteur ; 404 avant l'état.
- **Contrôleur** (`CustomerControllerTest`, `CustomerTestApplication`) : forme des réponses sans `createdBy` ni `tenantId`, tous les messages de l'AC 32, paramètres répétés, 401.
- **DTO** : `RequestDtoConstraintGuardTest` du module.
- **`*IT` PostgreSQL** (`customer`, avec `application-test.yaml` sur le schéma `customer`) :
  - unicité par tenant et plusieurs téléphones nuls ;
  - AC 15, 16, 21, avec plusieurs tours, en vérifiant le code d'erreur exact ;
  - compteur inchangé après rollback ;
  - AC 23 à 31, isolation de deux tenants sur chaque critère de recherche (AC 35).
- **`bootstrap`** :
  - parité des fonctions : `select count(*) from generate_series(1,65535) g where g not between 55296 and 57343 and catalog.search_key(chr(g)) is distinct from customer.search_key(chr(g))` doit donner 0 ;
  - `QuineApplicationIT` : schéma et historique `customer` ;
  - `AuthenticationEndToEndIT` : rôles, `X-Store-Id` ignoré, manager sans boutique, jeton plateforme, `createdBy` vérifié en base, attente, rejet, suspension, réintégration, fermeture ;
  - journaux : provoquer un doublon directement par le repository avec `OutputCaptureExtension` et vérifier que le numéro n'apparaît pas.
- `QueryParametersTest` pour la nouvelle surcharge, et un test de `IdentityCurrentActorProvider` (échec fermé).

### Réutilisation

- **SUP-1** : `CurrentActorProvider`, la surcharge `QueryParameters`, le même schéma de compteur dans son propre schéma ; promotion des règles de texte, du téléphone et de l'e-mail dans `shared` ; une troisième copie de `search_key`.
- **CUS-2** : `@Version` est déjà en place.
- **CUS-5** : la séparation `entered` / constructeur permet de reconnaître un code `CLI-` existant. Un import en masse devra ordonner ses insertions pour éviter les interblocages.

### Décisions du product owner (non bloquantes)

1. **`+33 0 6 12 34 56 78`, sans parenthèses, est accepté** et peut doublonner `+33612345678`. Le refuser de façon générale demanderait des règles par pays, car certains pays gardent le zéro.
   - **A (recommandée, appliquée par défaut)** : l'accepter comme limite connue et le signaler au front.
   - B : ajouter des règles propres à certains pays.

Aucune autre question.
