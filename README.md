# TripFlow : réservation de tours

**Groupe** : Amal Smairi, Eya Lakhal, Maysa Khalsi, Mohamed Ali Besbes, Mariem Yaakoubi

Dépôt : https://github.com/amal-smairi/TripFlow

Quatre microservices Quarkus. `tour-service` réserve un tour complet (vol + hôtel + paiement) et annule tout si une étape échoue.

| Service | Port | Rôle | Swagger | OpenAPI |
|---|---|---|---|---|
| `paiement-service` | 8081 | comptes, paiements, transactions, remboursements | http://localhost:8081/q/swagger-ui | [paiement-service.yaml](docs/openapi/paiement-service.yaml) |
| `hotel-service` | 8082 | chambres (V1 et V2) | http://localhost:8082/q/swagger-ui | [hotel-service.yaml](docs/openapi/hotel-service.yaml) |
| `vol-service` | 8083 | vols (V1 et V2) | http://localhost:8083/q/swagger-ui | [vol-service.yaml](docs/openapi/vol-service.yaml) |
| `tour-service` | 8084 | orchestration de la réservation | http://localhost:8084/q/swagger-ui | [tour-service.yaml](docs/openapi/tour-service.yaml) |

## Documentation

1. [APIs des microservices](docs/1-apis.md)
2. [Bonnes pratiques, patterns et codes HTTP](docs/2-bonnes-pratiques.md)
3. [Réservation de tour : saga, pannes et cohérence](docs/3-reservation-tour.md)
4. Preuves d’exécution : [scénarios normaux](docs/preuves/demo.md), [paiement arrêté](docs/preuves/demo-panne.md)
5. [Mise en marche](#lancer-le-projet)

## Lancer le projet

Prérequis : un **JDK 11** (version cible des `pom.xml`) et Git. Maven est téléchargé par le wrapper `mvnw`, et les bases H2 n'exigent aucune installation.

1. Récupérer le projet :

```
git clone https://github.com/amal-smairi/TripFlow.git
cd TripFlow
```

2. Démarrer les quatre services : `demarrer.cmd` sous Windows, `./demarrer.sh` sous Linux ou macOS. Pour un seul service, dans son dossier : `mvnw.cmd clean compile quarkus:dev -Ddebug=false`.
3. Attendre le message `Listening on` de chaque service, puis ouvrir http://localhost:8084/q/swagger-ui.

Les données de vol, d'hôtel et de paiement sont en mémoire et repartent de zéro à chaque démarrage. Seul le journal de `tour-service` est conservé, dans le dossier `tripflow` de l'utilisateur.

## Vérifier le fonctionnement

Avec les quatre services démarrés, à la racine du projet :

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

Pour la panne, arrêter `paiement-service`, puis lancer `java scripts/Demo.java panne`. Le résultat attendu est 503, avec le vol et l'hôtel libérés.

Chaque exécution écrit son résultat dans `docs/preuves/`. Les tests automatisés se lancent dans un dossier de service avec `mvnw.cmd test`.

## Variante : reservation-service

`reservation-service` (port 8080) est une variante asynchrone du même orchestrateur : il répond 202, puis on suit la réservation avec un GET. La documentation et les preuves portent sur `tour-service`.
