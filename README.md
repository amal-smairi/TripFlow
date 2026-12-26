# TripFlow : réservation de tours

**Groupe** : Amal Smairi, Eya Lakhal, Maysa Khalsi, Mohamed Ali Besbes, Mariem Yaakoubi

Dépôt : https://github.com/amal-smairi/TripFlow

Cinq microservices Quarkus. `auth-service` identifie les clients. `tour-service` réserve un tour complet (vol + hôtel + paiement) et annule tout si une étape échoue.

| Service | Port | Rôle | Swagger | OpenAPI |
|---|---|---|---|---|
| `paiement-service` | 8081 | comptes, paiements, remboursements | http://localhost:8081/q/swagger-ui | [paiement-service.yaml](docs/openapi/paiement-service.yaml) |
| `hotel-service` | 8082 | chambres (V1 et V2) | http://localhost:8082/q/swagger-ui | [hotel-service.yaml](docs/openapi/hotel-service.yaml) |
| `vol-service` | 8083 | vols (V1 et V2) | http://localhost:8083/q/swagger-ui | [vol-service.yaml](docs/openapi/vol-service.yaml) |
| `tour-service` | 8084 | orchestration de la réservation | http://localhost:8084/q/swagger-ui | [tour-service.yaml](docs/openapi/tour-service.yaml) |
| `auth-service` | 8085 | inscription, connexion, jetons JWT | http://localhost:8085/q/swagger-ui | [auth-service.yaml](docs/openapi/auth-service.yaml) |

## Documentation

1. [APIs des microservices](docs/1-apis.md)
2. [Bonnes pratiques, patterns et codes HTTP](docs/2-bonnes-pratiques.md)
3. [Réservation de tour : saga, pannes et cohérence](docs/3-reservation-tour.md)
4. [Authentification des clients par JWT](docs/4-authentification.md)
5. Preuves d’exécution : [scénarios normaux](docs/preuves/demo.md), [paiement arrêté](docs/preuves/demo-panne.md)
6. [Mise en marche](#lancer-le-projet)

## Lancer le projet

Prérequis : un **JDK 11** (version cible des `pom.xml`) et Git. Maven est téléchargé par le wrapper `mvnw`, et les bases H2 n'exigent aucune installation.

1. Récupérer le projet :

```
git clone https://github.com/amal-smairi/TripFlow.git
cd TripFlow
```

2. Démarrer les cinq services : `demarrer.cmd` sous Windows, `./demarrer.sh` sous Linux ou macOS. Pour un seul service, dans son dossier : `mvnw.cmd clean compile quarkus:dev -Ddebug=false`.
3. Attendre le message `Listening on` de chaque service, puis ouvrir http://localhost:8084/q/swagger-ui.

Les données de vol, d'hôtel et de paiement sont en mémoire et repartent de zéro à chaque démarrage. Le journal de `tour-service` et les utilisateurs d'`auth-service` sont conservés, dans le dossier `tripflow` de l'utilisateur.

## Se connecter

Consulter les vols et les chambres est public ; le reste demande un jeton. Dans Swagger : `POST /api/auth/register`, puis `POST /api/auth/login` sur le port 8085, et coller l'`accessToken` dans **Authorize** du service à appeler.

Un administrateur est créé au premier démarrage : `admin@tripflow.local`, avec le mot de passe écrit dans `tripflow/auth/admin.password` (dossier de l'utilisateur). Pour le choisir, définir `AUTH_ADMIN_MOT_DE_PASSE` avant ce premier démarrage. Cinq mots de passe faux bloquent la connexion 15 minutes. En cas d'oubli : `POST /api/auth/forgot-password`, puis `POST /api/auth/reset-password` avec le code reçu. En mode dev, l'email n'est pas envoyé : le code est écrit dans le journal d'`auth-service`.

C'est l'administrateur qui crée les vols, les chambres et les comptes ; le champ `proprietaireId` d'un compte est l'`id` du client.

## Lancer en HTTPS

`demarrer.cmd https` sous Windows, `./demarrer.sh https` sous Linux ou macOS. Un certificat local est créé au premier lancement dans `tripflow/tls`. Les ports deviennent 8441 à 8445, dans le même ordre, et HTTP est fermé. Le navigateur affiche un avertissement, normal pour un certificat auto-signé. La démonstration se lance alors avec `java -Dhttps=true scripts/Demo.java`.

## Vérifier le fonctionnement

Avec les cinq services démarrés, à la racine du projet :

```
java scripts/Demo.java
```

| Scénario | Code attendu | Résultat attendu |
|---|---|---|
| Réservation réussie | 201 | une place, une chambre et 300 en moins |
| Même demande renvoyée | 200 | rien ne change |
| Solde insuffisant | 409 | vol et hôtel libérés |
| Plus de chambre | 409 | vol libéré, compte intact |
| Annulation par le client | 200 | stocks et solde rendus |
| Jeton absent, faux ou expiré | 401 | rien n'est exécuté |
| Réservation ou compte d'un autre client | 403 | rien n'est modifié |

Pour la panne, arrêter `paiement-service`, puis lancer `java scripts/Demo.java panne`. Le résultat attendu est 503, avec le vol et l'hôtel libérés.

Chaque exécution écrit son résultat dans `docs/preuves/`. Les tests automatisés se lancent dans un dossier de service avec `mvnw.cmd test`.

## Variante : reservation-service

`reservation-service` (port 8080) est une variante asynchrone du même orchestrateur : il répond 202, puis on suit la réservation avec un GET. La documentation et les preuves portent sur `tour-service`.
