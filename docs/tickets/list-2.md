# LIST-2 : retirer l'exception de pagination sur `GET /api/users`

- **Statut :** en attente de la confirmation du front. Ne pas développer avant.
- **Origine :** `list-1.md`, décision Q3.

## Contexte

Depuis LIST-1, `GET /api/users` renvoie toute la liste quand `page` et `size` sont tous deux absents, par exception à la règle de pagination de `CLAUDE.md`.

## Condition de déclenchement

Le front confirme que tous ses écrans envoient `page` ou `size`, y compris les listes de choix.

## Critères d'acceptation

1. Sans `page` ni `size`, la réponse vaut `page=0`, `size=20`, comme les autres listes.
2. Le mode sans pagination est supprimé du code et des tests.
3. L'exception est retirée de `CLAUDE.md` et la collection Postman est mise à jour.
