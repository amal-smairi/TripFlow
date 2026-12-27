# Bonnes pratiques, patterns et codes HTTP

## Bonnes pratiques REST

| Pratique | Dans le projet |
|---|---|
| URLs orientées ressources | `/api/comptes`, `/api/v2/vols/{id}` |
| Verbes HTTP standards | GET lit, POST crée ou déclenche une action, PUT modifie, DELETE supprime |
| Actions métier explicites | `/reserver`, `/liberer`, `/debiter`, `/crediter` : le client ne calcule jamais le stock ou le solde |
| Versionnement dans l'URL | hôtel et vol gardent la V1 pendant que la V2 évolue |
| Suppression idempotente | supprimer deux fois la même ressource renvoie 204 les deux fois |
| Identifiants générés par le serveur | un `id` envoyé à la création est refusé (400) |
| Validation côté serveur | type obligatoire, capacité positive, stock et solde jamais négatifs |
| Montants exacts | `BigDecimal`, pas de `double` |
| Documentation générée | OpenAPI et Swagger UI dans chaque service |

## Patterns de conception

| Pattern | Où | Utilité |
|---|---|---|
| Architecture en couches | `api`, `service`, `repository`, `domain` | séparer HTTP, règles métier et base de données |
| Repository | `CompteRepository`, `ChambreRepository`, `VolRepository` | isoler l'accès à la base |
| Injection de dépendances | `@Inject`, `@ApplicationScoped` | des classes découplées |
| Exception Mapper | `exceptionsmappers` | traduire une exception métier en code HTTP à un seul endroit |
| Base par service | une base H2 par microservice | aucun service ne lit la base d'un autre |
| Fournisseur d'identité, jetons signés | `auth-service`, JWT RS256 | chaque service vérifie un jeton sans appeler `auth-service` à chaque requête |
| Opérations inverses | `reserver`/`liberer`, `debiter`/`crediter` | rendre la compensation possible |

## Codes HTTP

| Code | Signification dans le projet |
|---|---|
| 200 OK | lecture, modification ou action réussie |
| 201 Created | création en V2, paiement ou remboursement créé, avec l'en-tête `Location` |
| 204 No Content | suppression, sans corps de réponse |
| 400 Bad Request | données invalides, plus de place, solde insuffisant |
| 401 Unauthorized | jeton absent, expiré ou invalide ; identifiants incorrects |
| 403 Forbidden | rôle insuffisant, ou ressource d'un autre client |
| 404 Not Found | identifiant ou numéro inconnu |
| 409 Conflict | clé d'idempotence réutilisée pour une autre demande, paiement déjà actif, statut incompatible |
| 429 Too Many Requests | trop d'essais de connexion, avec l'en-tête `Retry-After` |

## Améliorations possibles

- **Refus métier en 409.** « Plus de place » et « solde insuffisant » renvoient 400 ; 409 Conflict distinguerait mieux ces refus d'une donnée mal formée.
- **V2 des comptes.** Elle renverrait 201 à la création d'un compte, comme l'hôtel et le vol.
- **Accès simultanés.** `reserver` lit puis écrit sans verrou. Un champ `@Version` (verrou optimiste) éviterait que deux clients prennent la dernière place.

[Retour au README](../README.md)
