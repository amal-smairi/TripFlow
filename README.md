# Microservices SOA : paiement, hotel, vol

Meme structure que le tuto `02-crud-hibernate-rest` (Quarkus 2.2, RESTEasy, Hibernate, OpenAPI),
avec une base H2 en memoire au lieu de PostgreSQL.

Dans le dossier d'un service :

    ./mvnw clean compile quarkus:dev      (Windows : mvnw.cmd ...)

| Service | Port | Swagger |
|---|---|---|
| paiement-service | 8081 | http://localhost:8081/q/swagger-ui |
| hotel-service | 8082 | http://localhost:8082/q/swagger-ui |
| vol-service | 8083 | http://localhost:8083/q/swagger-ui |

## Versions de l'API du vol-service

Le `vol-service` expose deux
ressources qui partagent le meme `VolService`, le meme repository et la meme table `Vols` :

| Version | Classe | Base URL | Particularite |
|---|---|---|---|
| V1 | `VolResource` | `/api/vols` | retourne directement l'objet, erreurs gerees par les `ExceptionMapper` |
| V2 | `VolResourceV2` | `/api/v2/vols` | retourne des `Response` avec codes explicites : `201 Created` (+ en-tete `Location`) a la creation, `404`/`400` geres dans la methode, `204` a la suppression |

Endpoints V2 : `GET /api/v2/vols`, `GET /api/v2/vols/{id}`, `POST /api/v2/vols`, `PUT /api/v2/vols`,
`DELETE /api/v2/vols/{id}`, `POST /api/v2/vols/{id}/reserver`, `POST /api/v2/vols/{id}/liberer`.


## Versions de l'API du hotel-service

Le `hotel-service` expose deux
ressources qui partagent le meme `ChambreService`, le meme repository et la meme table `Chambres` :

| Version | Classe | Base URL | Particularite |
|---|---|---|---|
| V1 | `ChambreResource` | `/api/chambres` | retourne directement l'objet, erreurs gerees par les `ExceptionMapper` |
| V2 | `ChambreResourceV2` | `/api/v2/chambres` | retourne des `Response` avec codes explicites : `201 Created` (+ en-tete `Location`) a la creation, `404`/`400` geres dans la methode, `204` a la suppression |

Le `ChambreService` valide les chambres a la creation et a la modification (V1 et V2) :
type obligatoire, `capacite` > 0, `nombreDispo` >= 0 ; sinon `400 Bad Request`.

Endpoints V2 :

| Methode | URL | Codes |
|---|---|---|
| GET | `/api/v2/chambres` | `200` + liste |
| GET | `/api/v2/chambres/{id}` | `200`, `404` |
| POST | `/api/v2/chambres` | `201` + `Location: /api/v2/chambres/{id}`, `400` |
| PUT | `/api/v2/chambres` | `200`, `404`, `400` |
| DELETE | `/api/v2/chambres/{id}` | `204` |
| POST | `/api/v2/chambres/{id}/reserver` | `200`, `404`, `400` (plus de chambre disponible) |
| POST | `/api/v2/chambres/{id}/liberer` | `200`, `404`, `400` |
