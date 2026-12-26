# APIs des microservices

Les APIs échangent du JSON. Les identifiants sont des UUID générés par le serveur. Les erreurs 4xx des trois services de base sont renvoyées en texte simple.

## paiement-service (port 8081)

| Méthode | URL | Rôle | Codes |
|---|---|---|---|
| GET | `/api/comptes` | lister | 200 |
| GET | `/api/comptes/{id}` | lire | 200, 404 |
| GET | `/api/comptes/numero/{numero}` | lire par numéro | 200, 404 |
| POST | `/api/comptes` | créer | 200, 400 |
| PUT | `/api/comptes` | modifier | 200, 400, 404 |
| DELETE | `/api/comptes/{id}` | supprimer | 204 |
| POST | `/api/comptes/{id}/debiter?montant=` | débiter | 200, 400, 404, 409 |
| POST | `/api/comptes/{id}/crediter?montant=` | créditer (compensation) | 200, 400, 404, 409 |
| GET | `/api/comptes/{id}/solde?montant=` | vérifier le solde | 200, 404 |
| POST | `/api/paiements` | créer un paiement | 201, 200, 400, 404, 409 |
| GET | `/api/paiements` | lister les paiements | 200 |
| GET | `/api/paiements/{id}` | lire un paiement | 200, 404 |
| GET | `/api/paiements/{id}/statut` | lire le statut | 200, 404 |
| GET | `/api/paiements/compte/{compteId}` | paiements d’un compte | 200 |
| GET | `/api/paiements/reservation/{reservationId}` | paiements d’une réservation | 200 |
| POST | `/api/paiements/{id}/confirmer` | confirmer un virement | 200, 404, 409 |
| POST | `/api/paiements/{id}/refuser` | refuser un virement | 200, 404, 409 |
| POST | `/api/paiements/{id}/remboursements` | rembourser | 201, 200, 400, 404, 409 |
| GET | `/api/paiements/{id}/remboursements` | remboursements d’un paiement | 200, 404 |
| GET | `/api/paiements/{id}/remboursements/total` | total remboursé | 200, 404 |
| GET | `/api/remboursements` | lister les remboursements | 200 |
| GET | `/api/remboursements/{id}` | lire un remboursement | 200, 404 |
| GET | `/api/transactions` | historique (filtres `compteId`, `paiementId`) | 200 |
| GET | `/api/transactions/{id}` | lire une transaction | 200, 404 |

`Idempotency-Key` est obligatoire pour créer un paiement ou un remboursement, et facultative pour `debiter` et `crediter`. Un paiement par solde insuffisant est créé (201) avec le statut `REFUSE`.

## hotel-service (port 8082) et vol-service (port 8083)

Les deux APIs ont la même forme. `{base}` vaut `/api/v2/chambres` pour l'hôtel et `/api/v2/vols` pour le vol.

| Méthode | URL | Rôle | Codes |
|---|---|---|---|
| GET | `{base}` | lister | 200 |
| GET | `{base}/{id}` | lire | 200, 404 |
| POST | `{base}` | créer | 201 + `Location`, 400 |
| PUT | `{base}` | modifier | 200, 400, 404 |
| DELETE | `{base}/{id}` | supprimer | 204 |
| POST | `{base}/{id}/reserver` | prendre une place | 200, 400, 404 |
| POST | `{base}/{id}/liberer` | rendre une place | 200, 400, 404 |

La V1 reste disponible (`/api/chambres`, `/api/vols`). Seule différence visible : la création y renvoie 200 au lieu de 201.

## tour-service (port 8084)

| Méthode | URL | Rôle | Codes |
|---|---|---|---|
| POST | `/api/v1/tours` | réserver un tour | 201, 200, 202, 400, 409, 503, 504 |
| GET | `/api/v1/tours` | lister | 200 |
| GET | `/api/v1/tours/{id}` | suivre une réservation | 200, 404 |
| POST | `/api/v1/tours/{id}/annuler` | annuler et rembourser | 200, 202, 404, 409 |

Exemple de demande, avec un en-tête `Idempotency-Key` facultatif :

```json
{
  "volId": "<uuid du vol>",
  "chambreId": "<uuid de la chambre>",
  "compteId": "<uuid du compte>",
  "montant": 300
}
```

## Fichiers OpenAPI

- [paiement-service](openapi/paiement-service.yaml)
- [hotel-service](openapi/hotel-service.yaml)
- [vol-service](openapi/vol-service.yaml)
- [tour-service](openapi/tour-service.yaml)

[Retour au README](../README.md)
