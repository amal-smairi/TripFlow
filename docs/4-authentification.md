# Authentification des clients par JWT

Le **client** est la personne qui réserve un tour. `auth-service` l'identifie et lui remet des jetons ; les autres services vérifient ces jetons et appliquent les droits.

```mermaid
flowchart LR
  C[Client] -->|1. register / login| A["auth-service :8085"]
  C -->|2. jeton CLIENT| T["tour-service :8084"]
  T -->|secret du service| A
  T -->|jeton SERVICE| V["vol :8083"]
  T -->|jeton SERVICE| H["hôtel :8082"]
  T -->|jeton SERVICE + clientId| P["paiement :8081"]
```

## Jetons

| Jeton | Durée | Contenu | Utilité |
|---|---|---|---|
| `accessToken` | 15 min | JWT signé RS256 : `sub` (id), `upn` (email), `groups` (rôle) | accompagne chaque requête |
| `refreshToken` | 7 jours, usage unique | 256 bits aléatoires, stockés hachés (SHA-256) | obtenir deux nouveaux jetons |

- **Vérification locale.** Chaque service vérifie la signature, l'émetteur, l'audience et l'expiration avec la clé publique (`/api/auth/jwks`). Seul `auth-service` détient la clé privée.
- **Rotation.** Réutiliser un `refreshToken` déjà échangé ferme toute la session : il a peut-être été volé.
- **Déconnexion.** Elle ferme la session. Un `accessToken` déjà émis reste valable jusqu'à son expiration.

## Essais de connexion

| Limite, sur 15 minutes | Maximum | Protège contre |
|---|---|---|
| par email et adresse IP | 5 échecs | la recherche du mot de passe d'un client |
| par adresse IP | 20 échecs | un même mot de passe essayé sur beaucoup d'emails |

Au-delà, la réponse est 429 avec `Retry-After`, même si le mot de passe est bon. Un email inconnu est bloqué de la même façon, pour ne pas révéler les comptes existants. Une connexion réussie remet le compteur de l'email à zéro.

## Mot de passe oublié

1. `POST /api/auth/forgot-password` avec l'email. La réponse est toujours 202, que l'email existe ou non.
2. Le client reçoit un code valable 30 minutes, à usage unique. Une nouvelle demande remplace le code précédent.
3. `POST /api/auth/reset-password` avec le code et le nouveau mot de passe. Toutes les sessions ouvertes sont fermées.

En mode dev, l'email n'est pas envoyé : son texte est écrit dans le journal d'`auth-service`. Pour un vrai envoi, définir `QUARKUS_MAILER_MOCK=false`, `QUARKUS_MAILER_HOST`, `QUARKUS_MAILER_PORT`, `QUARKUS_MAILER_USERNAME` et `QUARKUS_MAILER_PASSWORD`.

## HTTPS

`demarrer.sh https` (ou `demarrer.cmd https`) active le profil `https` de chaque service. `scripts/Certificats.java` crée d'abord, dans `tripflow/tls`, un certificat auto-signé pour `localhost` et la liste des certificats acceptés par les services entre eux. HTTP est fermé, y compris pour les appels internes.

| Service | paiement | hôtel | vol | tour | auth | reservation |
|---|---|---|---|---|---|---|
| Port HTTPS | 8441 | 8442 | 8443 | 8444 | 8445 | 8440 |

Un certificat refusé par un service appelant est traité comme une panne : la connexion échoue avant l'envoi de la requête.

## Droits

| Action | Qui |
|---|---|
| Consulter les vols et les chambres | tout le monde |
| Réserver un tour | `CLIENT` |
| Lire ou annuler une réservation | le client qui l'a faite, `ADMIN` |
| Lire un compte et ses paiements | son propriétaire, `ADMIN` |
| Créer ou créditer un compte, gérer les stocks | `ADMIN` |
| `reserver`, `liberer`, `debiter`, payer, annuler un paiement | `SERVICE` |

L'identité du client vient toujours du jeton, jamais du corps de la requête. Un point d'accès sans rôle déclaré est refusé par défaut.

## Appels entre services

`tour-service` et `reservation-service` utilisent leur propre jeton `SERVICE`, pas celui du client : la reprise automatique peut compenser une réservation quand le client n'est plus connecté.

Un **401** d'un service appelé n'est pas un refus métier : rien n'a été exécuté. Le jeton est renouvelé une fois et l'appel rejoué. Si `auth-service` est arrêté, l'étape est traitée comme une panne et la reprise réessaie plus tard. Des appels simultanés partagent une seule demande de jeton.

## Fichiers secrets

`auth-service` les crée au premier démarrage dans `tripflow/auth` (dossier de l'utilisateur), hors du dépôt Git : clé privée, mot de passe `ADMIN`, secret de chaque service, base des utilisateurs. Si les services ne sont pas sur la même machine, fournir le secret avec `AUTH_SERVICE_SECRET`.

## Limites connues

- **HTTPS au choix.** Sans l'option `https`, les échanges ne sont pas chiffrés. En production, il faudrait un certificat signé par une autorité reconnue.
- **Compteurs en mémoire.** Les essais de connexion repartent de zéro au redémarrage et ne seraient pas partagés entre plusieurs instances.
- **Email.** L'adresse n'est pas vérifiée à l'inscription.
- **Anciennes réservations.** Celles d'avant l'authentification n'ont pas de client : seul un `ADMIN` les voit.
- **Compte d'un autre client.** Le contrôle a lieu à l'étape du paiement : la réservation est annulée et `tour-service` répond 409, pas 403.

[Retour au README](../README.md)
