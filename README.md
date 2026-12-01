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
