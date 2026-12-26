package enit.tour.client;

import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import javax.json.Json;
import javax.json.JsonObject;
import javax.json.JsonReader;

import enit.tour.exceptions.ServiceIndisponibleException;

/**
 * Jeton SERVICE presente aux autres microservices. Il est garde en memoire et demande a auth-service
 * seulement quand il manque, va expirer ou a ete refuse. On n'utilise pas le jeton du client : la
 * reprise automatique compense aussi des reservations quand le client n'est plus connecte.
 */
public class JetonService {

    /** un jeton est renouvele un peu avant son expiration */
    private static final long MARGE_S = 30;

    private final String url;
    private final String service;
    private final Optional<String> secret;
    private final Path fichierSecret;
    private final Duration timeout;
    private final HttpClient http;

    private String jeton;
    private Instant expireLe = Instant.MIN;

    /** secret : si absent, il est lu dans fichierSecret, cree par auth-service a son demarrage. */
    public JetonService(String url, String service, Optional<String> secret, Path fichierSecret,
            Duration timeout) {
        this.url = url;
        this.service = service;
        this.secret = secret;
        this.fichierSecret = fichierSecret;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(timeout)
                .build();
    }

    /** synchronized : des appels simultanes attendent une seule et meme demande de jeton. */
    public synchronized String obtenir() throws ServiceIndisponibleException {
        if (jeton == null || !Instant.now().isBefore(expireLe)) {
            demander();
        }
        return jeton;
    }

    /** A appeler apres un 401. Si un autre appel a deja remplace le jeton refuse, on reprend le sien. */
    public synchronized String remplacer(String refuse) throws ServiceIndisponibleException {
        if (refuse.equals(jeton)) {
            jeton = null;
        }
        return obtenir();
    }

    private void demander() throws ServiceIndisponibleException {
        try {
            String cle = secret.isPresent() ? secret.get() : Files.readString(fichierSecret).trim();
            String corps = Json.createObjectBuilder().add("service", service).add("secret", cle)
                    .build().toString();
            HttpRequest requete = HttpRequest.newBuilder(URI.create(url + "/api/auth/service-token"))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(corps))
                    .build();
            HttpResponse<String> reponse = http.send(requete, HttpResponse.BodyHandlers.ofString());
            if (reponse.statusCode() != 200) {
                throw new ServiceIndisponibleException("auth-service refuse le jeton de " + service
                        + " : code " + reponse.statusCode());
            }
            try (JsonReader lecteur = Json.createReader(new StringReader(reponse.body()))) {
                JsonObject o = lecteur.readObject();
                String recu = o.getString("accessToken");
                expireLe = Instant.now().plusSeconds(o.getJsonNumber("expiresIn").longValue() - MARGE_S);
                jeton = recu;
            }
        } catch (IOException e) {
            throw new ServiceIndisponibleException("auth-service indisponible");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceIndisponibleException("auth-service : appel interrompu");
        } catch (RuntimeException e) {
            throw new ServiceIndisponibleException("auth-service : reponse illisible");
        }
    }
}
