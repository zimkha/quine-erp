# SUP-1 : Créer, lister et consulter les fournisseurs d'un tenant

- **Statut :** rédigé et conçu à partir de `customer-supplier-overview.md` (décisions PO acceptées) et de `cus-1.md`.
- **Acteurs :** `OWNER` et `MANAGER`. `STAFF` et plateforme : aucun accès.

## User stories

- En tant qu'`OWNER` ou `MANAGER`, je veux enregistrer un fournisseur, afin que toutes mes boutiques le reconnaissent.
- Je veux le retrouver par nom, code, téléphone ou e-mail et filtrer par statut et ville.
- Je veux consulter sa fiche, avec son délai de paiement.

## Critères d'acceptation

Les critères 1 à 39 de `cus-1.md` s'appliquent en remplaçant « client » par « fournisseur », `CUSTOMER` par
`SUPPLIER` et `CLI-` par `FOU-`, avec les différences suivantes :

1. **Pas de type** (`INDIVIDUAL`/`COMPANY`) : ni dans la fiche, ni en filtre.
2. **Pays** (`country`) : facultatif, texte libre d'une ligne, 100 caractères au plus (`INVALID_COUNTRY`).
3. **Délai de paiement** (`paymentTermDays`) : facultatif, nombre entier de jours de 0 à 365 (0 = comptant). Une
   fraction ou une valeur hors bornes donne 422 `INVALID_PAYMENT_TERM`, sans arrondi. Une valeur non numérique donne
   400.
4. **Téléphone :** unique par tenant **parmi les fournisseurs**, comme pour les clients (un fournisseur est reconnu
   par son code ou son téléphone à l'import, SUP-4). Un client et un fournisseur peuvent avoir le même numéro
   (Q7 : fiches indépendantes).
5. La raison sociale n'est pas unique.

## Endpoints (tenant-scoped, `X-Store-Id` ignoré)

| Endpoint | Succès | Erreurs propres |
|---|---|---|
| `POST /api/suppliers` | 201 | 409 `SUPPLIER_CODE_ALREADY_EXISTS`, `SUPPLIER_PHONE_ALREADY_EXISTS` ; 422 |
| `GET /api/suppliers?q=&status=&city=&page=&size=` | 200 `{items, page, size, totalElements}` | 400 |
| `GET /api/suppliers/{supplierId}` | 200 | 404 `SUPPLIER_NOT_FOUND` |

Réponse : `{supplierId, code, name, phone, email, address, city, country, taxIdentifier, paymentTermDays, note,
status, createdAt, version}`.

## Conception

- Module `supplier`, agrégat **tenant** `Supplier`, schéma `supplier`, sur le modèle de `customer` (CUS-1) : compteur
  par tenant, contraintes d'unicité en base, copie de `search_key` (parité testée dans `bootstrap`), port
  `TenantActivity` implémenté dans `bootstrap`.
- Comme prévu par CUS-1, les règles de texte, le téléphone et l'e-mail passent dans `shared`
  (`com.zim.shared.value`), et `InvalidValueException` dans `com.zim.shared.domain`. Aucun changement de comportement
  pour les clients.

## Hors périmètre

Modification et désactivation (SUP-2), contacts (SUP-3), import (SUP-4), articles (SUP-5), solde et historique.
