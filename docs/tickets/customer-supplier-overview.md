# Modules Clients et Fournisseurs : présentation fonctionnelle

Analyse seule, aucun fichier modifié. Les choix de découpage technique sont des propositions à valider par l'Architecte.

## En bref

- **Fiches clients et fournisseurs :** communes à toute l'entreprise (tenant).
- **Activité** (ventes, achats, dettes, paiements) : propre à chaque boutique.
- **Livrable dès maintenant :** fiches, recherche, contacts, accès caisse pour les clients, import, conditions de crédit, articles d'un fournisseur.
- **Après `sales`, `purchasing` et `cash` :** soldes, historiques, contrôle du plafond, relances.
- **Point le plus structurant :** qui détient le solde d'un client (section 3).

## 1. Objet, acteurs et rôles

- **Clients (`customer`)** : savoir à qui l'on vend, le retrouver vite à la caisse, et à terme suivre ce qu'il doit.
- **Fournisseurs (`supplier`)** : savoir chez qui l'on achète, à quelles conditions, et à terme ce qu'on lui doit.

| Capacité (proposée) | OWNER | MANAGER | STAFF |
|---|---|---|---|
| Consulter et rechercher les clients | Oui | Oui | Oui, clients actifs, depuis sa boutique |
| Créer un client | Oui | Oui | Oui, création rapide (nom, téléphone) |
| Modifier, désactiver, réactiver | Oui | Oui | Non |
| Plafond de crédit, blocage | Oui | Non | Non |
| Importer des clients | Oui | Oui | Non |
| Voir la dette d'un client | Toutes boutiques | Toutes boutiques | Boutique courante seulement |
| Fournisseurs (tout) | Oui | Oui | Aucun accès |

- Aujourd'hui `STAFF` n'accède qu'à `/api/me`. Le client à la caisse serait son premier accès métier.
- La plateforme n'accède à aucune de ces données.
- Comme pour le catalogue, tout est refusé si l'organisation n'est pas `ACTIVE`.

## 2. Fonctionnalités

### 2.1 Clients

**Fiche**

| Donnée | Règle proposée |
|---|---|
| Code client | Unique par entreprise, immuable, généré s'il n'est pas saisi |
| Type | Particulier ou entreprise |
| Nom | Obligatoire, non unique |
| Téléphone | Facultatif, normalisé, unique par entreprise s'il est renseigné (Q6) |
| E-mail, adresse, ville | Facultatifs |
| Identifiant fiscal (NINEA ou autre) | Facultatif, entreprises |
| Note | Facultative, visible de toutes les boutiques |
| Statut | `ACTIVE` ou `INACTIVE` |
| Créé le, créé par, version | Automatiques |

**Règles**

- Aucune suppression physique.
- Un client inactif reste consultable et peut encore régler ses dettes, mais ne reçoit plus de nouvelle vente.
- Un client d'un autre tenant est indiscernable d'un client absent (404).
- La modification exige la version lue. Répéter une désactivation donne `CUSTOMER_ALREADY_INACTIVE`.
- La vente au comptant sans client reste possible. On ne crée pas de faux client « de passage ». Une vente à crédit exige un client.

**Contacts (clients entreprise)** : nom, fonction, téléphone, e-mail, un contact principal. Proposition : 10 au maximum, affichés dans le détail du client.

**Recherche et liste** : paginée (20 par défaut, 100 au plus), `q` sur nom, code, téléphone et e-mail sans tenir compte de la casse ni des accents, filtres statut, type et ville.

**Conditions de crédit**

- Plafond dans la devise de l'organisation (0 = pas de crédit, valeur par défaut), délai de paiement en jours, blocage du crédit distinct de la désactivation.
- Chaque changement est historisé (auteur, date, ancienne et nouvelle valeur).
- Elles peuvent être saisies maintenant, mais ne seront appliquées qu'avec les ventes. L'écran ne doit pas laisser croire le contraire.

**Import CSV** (sur le modèle de l'import produits)

- Vérification préalable, tout ou rien, 5 000 lignes et 5 Mo, UTF-8.
- Un client déjà présent (même code ou même téléphone) est ignoré et signalé.
- Chaque ligne doit porter un code ou un téléphone, sinon un second envoi du fichier créerait des doublons.
- L'import ne crée aucune dette. La reprise des dettes existantes est un import distinct, par boutique, livré avec le compte client.

### 2.2 Fournisseurs

**Fiche** : code, raison sociale ou nom, téléphone, e-mail, adresse, ville, pays, identifiant fiscal, délai de paiement, note, statut, contacts. Les règles de cycle de vie sont celles des clients. La raison sociale n'est pas imposée unique ; le code l'est.

**Liste** : paginée, `q` (nom, code, téléphone, e-mail), filtres statut et ville (attendus par le front).

**Articles du fournisseur** : quels produits du catalogue il livre, avec sa propre référence. Sans prix à ce stade : les prix d'achat arrivent avec les achats.

**Import CSV** : mêmes règles que pour les clients.

**Écarté pour l'instant :** coordonnées bancaires et numéros de paiement mobile (risque de fraude ; à traiter avec les paiements, `OWNER` seul et tracé), évaluation des fournisseurs, documents joints.

### 2.3 Dépendances

| Fonction | Disponible |
|---|---|
| Fiches, contacts, recherche, statut, import | Maintenant |
| Accès caisse `STAFF` aux clients | Maintenant |
| Saisie des conditions de crédit | Maintenant (sans effet avant `sales`) |
| Articles du fournisseur | Maintenant (`catalog` existe) |
| Solde, relevé de compte, reprise de dettes | Avec `sales` et `cash` (Q4) |
| Contrôle du plafond et du blocage | Avec `sales` |
| Historique des ventes, « dernière vente » | Avec `sales` |
| Historique des commandes, réceptions, prix d'achat | Avec `purchasing` |
| Dette envers un fournisseur | Avec `purchasing` et `cash` |
| Relances SMS ou e-mail | Avec `notification` |
| Palmarès, créances par ancienneté | Avec `reporting` |

Le front prévoit une colonne « dernière vente » pour les clients : elle ne peut pas être livrée avant `sales`.

## 3. Relations avec les autres modules

### 3.1 Qui détient quoi

| Module | Détient | Reçoit de `customer` / `supplier` | Leur fournit |
|---|---|---|---|
| `organization` | Devise, boutiques, état de l'organisation | Rien | Devise, état `ACTIVE`, existence d'une boutique |
| `identity` | Utilisateurs, rôles, rattachements | Rien | Tenant, boutique courante, auteur d'une action |
| `catalog` | Produits et prix de vente | Rien | Existence et libellé d'un produit (articles fournisseur) |
| `sales` | Ventes, lignes, reste à payer de chaque vente | Client actif, nom, conditions de crédit | Historique des achats du client, dernière vente |
| `purchasing` | Commandes, réceptions, prix d'achat | Fournisseur actif, nom, délai, articles | Historique et derniers prix |
| `cash` | Mouvements d'argent, sessions de caisse | Identité du client ou du fournisseur | Encaissements et décaissements |
| `inventory` | Stock et mouvements | Aucun lien direct (passe par `purchasing` et `sales`) | Rien |
| `notification` | Envois et leur statut | Coordonnées et accord du destinataire | Rien |
| `reporting` | Aucune donnée propre | Lecture des fiches et soldes | Synthèses |

Respect du monolithe modulaire :

- Aucun module métier ne dépend d'un autre. Chacun déclare ses ports, implémentés dans `bootstrap`.
- Aucune clé étrangère entre schémas. Les autres modules référencent un client ou un fournisseur par son identifiant.
- Les événements de domaine actuels ne sont pas consommables d'un module à l'autre. Les échanges passent donc par des ports, et le contrat d'événement reste à définir avec le premier consommateur.

### 3.2 Le solde : à décider avant `sales` et `cash`

Sans propriétaire unique, `sales`, `cash` et `customer` calculeraient chacun leur version de la dette.

**Proposition BA :**

- `customer` tient un **compte client par boutique** : écritures de dette (vente à crédit, reprise initiale), de règlement, d'avoir et de correction. Le solde est leur somme.
- `sales` détient la vente et son état « payée / à encaisser ».
- `cash` détient l'argent reçu.
- `supplier` fait de même pour ce que l'entreprise doit.
- Une écriture ne se modifie ni ne se supprime, elle se contre-passe.

**Alternative :** `sales` détient les créances. Moins de coordination, mais la reprise de dettes et les règlements globaux y trouvent mal leur place.

### 3.3 À décider maintenant pour éviter une reprise

1. Pas de champ « solde » dans la fiche client.
2. Identifiants stables et aucune suppression.
3. Une vente et une commande figent le nom (et l'identifiant fiscal) au moment de l'opération : corriger la fiche ne réécrit pas le passé.
4. Enregistrer l'auteur des créations et des changements sensibles dès la première tranche. Il ne se reconstitue pas après coup. Les modules métier n'ont aujourd'hui accès qu'au tenant et à la boutique, pas à l'utilisateur, et les utilisateurs n'ont pas de nom, seulement un e-mail.
5. Montants avec les décimales de la devise (`XOF` 0, `EUR` et `USD` 2), devise portée par l'organisation. Le front demande ce format.
6. L'audit côté tenant n'existe pas : seul le journal plateforme existe. L'historique du crédit est à construire.
7. La lecture de fichier CSV vit aujourd'hui dans `catalog`, dont `customer` et `supplier` ne peuvent pas dépendre. Il faut la mutualiser avant les imports.

## 4. Classement tenant ou boutique

| Agrégat | Classement | Accès |
|---|---|---|
| Client et ses contacts | Tenant | Tenant pour `OWNER`/`MANAGER` ; route de caisse liée à la boutique pour `STAFF` |
| Conditions de crédit | Tenant | `OWNER` en écriture |
| Écritures du compte client (plus tard) | **Boutique** | Boutique courante ; consolidé réservé à `OWNER`/`MANAGER` |
| Fournisseur, contacts, articles | Tenant | `OWNER`/`MANAGER` |
| Écritures du compte fournisseur (plus tard) | **Boutique** | Même principe |
| Ventes, réceptions, caisse | **Boutique** | Hors de ces modules |

**Compromis sur la fiche client**

- **Commune (recommandé)** : un client connu à Dakar est reconnu à Thiès, sans doublon, avec un plafond unique. En contrepartie, un vendeur voit les coordonnées et la note de clients qu'il n'a jamais servis. Il ne voit jamais leurs achats ni leur dette dans une autre boutique.
- **Par boutique** : étanchéité totale, mais doublons, dettes éclatées et reporting difficile. Passer plus tard d'un modèle à l'autre serait une reprise lourde.

**Route de caisse :** je la propose liée à la boutique (`X-Store-Id`), même si la fiche est commune. Seul un vendeur rattaché à une boutique active y accède, et la boutique de création est tracée.

## 5. Découpage proposé

| Ordre | Ticket | Périmètre | Dépend de | Critères clés |
|---|---|---|---|---|
| 1 | **CUS-1** | Créer, lister avec `q` et filtres, consulter | Q1, Q6 | Isolation entre deux tenants ; téléphone en double refusé, y compris en simultané ; liste paginée ; `STAFF` en 403 |
| 2 | **CUS-2** | Modifier, désactiver, réactiver | CUS-1 | Version périmée refusée ; état répété signalé ; code immuable |
| 3 | **SUP-1** | Créer, lister avec `q`, statut et ville, consulter | CUS-1 (modèle) | Isolation ; code unique par tenant ; `STAFF` en 403 |
| 4 | **SUP-2** | Modifier, désactiver, réactiver | SUP-1 | Comme CUS-2 |
| 5 | **CUS-3** | Contacts d'un client entreprise | CUS-2 | Un seul principal ; refusé pour un particulier ; 10 au plus |
| 6 | **SUP-3** | Contacts d'un fournisseur | SUP-2 | Un seul principal |
| 7 | **CUS-4** | Caisse : rechercher, consulter, créer rapidement | CUS-2, Q2 | Boutique obligatoire et rattachement vérifié ; clients inactifs absents ; aucune modification possible |
| 8 | **TECH-1** | Mutualiser la lecture CSV (sans effet visible) | Rien | Import produits inchangé |
| 9 | **CUS-5** | Import clients | CUS-2, TECH-1 | Tout ou rien ; second envoi sans doublon ; vérification sans écriture |
| 10 | **SUP-4** | Import fournisseurs | SUP-2, TECH-1 | Comme CUS-5 |
| 11 | **CUS-6** | Conditions de crédit et historique | CUS-2, Q3 | `OWNER` seul ; plafond positif ou nul ; chaque changement tracé |
| 12 | **SUP-5** | Articles d'un fournisseur | SUP-2 | Produit du même tenant ; pas de doublon ; liste paginée |

Les clients passent avant les fournisseurs parce que les ventes en dépendent. Si les achats sont prioritaires, les deux séries peuvent être inversées.

**À ouvrir avec les modules suivants**

| Ticket | Contenu | Avec |
|---|---|---|
| CUS-7 | Compte client, reprise de dettes, règlements | `sales`, `cash` |
| CUS-8 | Contrôle du plafond et du blocage à la vente | `sales` |
| CUS-9 | Historique des achats, dernière vente | `sales` |
| SUP-6 | Historique des commandes et prix d'achat | `purchasing` |
| SUP-7 | Compte fournisseur | `purchasing`, `cash` |
| CUS-10 | Relances | `notification` |

## 6. Questions au product owner

**Q1. Les clients et fournisseurs sont-ils communs à toutes les boutiques ?**
- **A (recommandée)** : fiches communes, activité et dettes par boutique.
- B : fiches propres à chaque boutique.
- C : fournisseurs communs, clients par boutique.

**Q2. Que fait un vendeur (`STAFF`) sur les clients ?**
- **A (recommandée)** : rechercher, consulter et créer rapidement.
- B : consulter seulement.
- C : aucun accès, la vente à un client identifié passe alors par un responsable.

**Q3. Le plafond de crédit s'applique-t-il à l'entreprise ou à chaque boutique, et que voit le vendeur ?**
- **A (recommandée)** : un plafond pour l'entreprise. Le vendeur voit la dette de sa boutique et un simple « crédit accepté ou refusé » pour la vente en cours. Ce refus peut laisser deviner une dette ailleurs : est-ce acceptable ?
- B : un plafond par boutique. Étanchéité totale, mais un client peut cumuler les dettes.
- C : le vendeur voit la dette totale. Contraire à l'isolation des boutiques.

Qui fixe le plafond ? Recommandé : `OWNER` seul.

**Q4. Vendez-vous à crédit, et faut-il suivre les dettes avant l'arrivée des ventes ?**
- **A (recommandée)** : le compte client arrive avec les ventes et la caisse.
- B : un carnet de dettes dès maintenant, avec règlements saisis à la main. Utile tout de suite, mais ces encaissements échapperont à la caisse et seront à reprendre.
- C : pas de crédit. Plafond, CUS-6, CUS-7 et CUS-8 disparaissent.

**Q5. Un règlement porte-t-il sur une vente précise ou sur le compte global du client ?**
- **A (recommandée)** : sur le compte, imputé aux ventes les plus anciennes, avec choix manuel possible. Cela permet l'état « payée / à encaisser » attendu par le front.
- B : toujours sur une vente désignée.
- C : compte global seul, sans état par vente.

**Q6. Comment éviter les doublons de clients ?**
- **A (recommandée)** : téléphone unique par entreprise quand il est renseigné.
- B : doublon autorisé après un avertissement (numéros partagés dans une famille ou une société).
- C : aucun contrôle.

**Q7. Une même société peut-elle être cliente et fournisseur ?**
- **A (recommandée)** : deux fiches indépendantes, sans compensation des dettes.
- B : un « tiers » unique avec les deux rôles. Cela fusionne les deux modules et doit être tranché avant CUS-1.

**Q8. Certains clients ont-ils des prix différents (grossiste, détail, remise attitrée) ?**
- **A (recommandée)** : non pour l'instant.
- B : oui, par catégories de clients. À connaître avant la tranche prix du catalogue (CAT-C4).

**Q9. Achetez-vous dans une autre devise que celle de l'entreprise ?**
- **A (recommandée)** : non, une seule devise.
- B : oui. Fournisseurs, achats et dettes portent alors une devise et un taux de change.

**Q10. Que faire si un particulier demande l'effacement de ses données ?**
- **A (recommandée)** : prévoir plus tard une anonymisation de la fiche, qui conserve les opérations. Les obligations exactes, y compris sur les noms figés dans les ventes, sont à confirmer par un juriste (`XOF` : autorité sénégalaise de protection des données ; `EUR` : RGPD).
- B : rien de prévu au premier lancement.

Les questions Q1, Q6 et Q7 sont à trancher avant CUS-1, Q2 avant CUS-4, Q3 avant CUS-6, Q8 avant CAT-C4, Q4, Q5 et Q9 avant `sales` et `purchasing`.

---

Sources principales :
- `/Users/khazim/Documents/quine-erp/CLAUDE.md`
- `/Users/khazim/Documents/quine-erp/docs/conventions-store-isolation.md`
- `/Users/khazim/Documents/quine-erp/docs/tickets/catalog-C1.md`
- `/Users/khazim/Documents/quine-erp/docs/tickets/catalog-C8.md`
- `/Users/khazim/Documents/quine-erp/docs/tickets/store-isolation.md`
- `/Users/khazim/Documents/quine-erp-front/docs/besoins-backend-front.md`

## Décisions du product owner

Les recommandations du BA pour Q1 à Q10 sont acceptées (option A partout). Pour Q3, le propriétaire (`OWNER`) seul fixe le plafond, et le refus en caisse qui peut laisser deviner une dette ailleurs est accepté.
