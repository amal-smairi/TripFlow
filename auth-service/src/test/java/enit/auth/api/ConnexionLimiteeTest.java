package enit.auth.api;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/** 5 essais rates par email, puis 429 pendant 15 minutes. */
@QuarkusTest
public class ConnexionLimiteeTest {

    private static final String MDP = "motdepasse-de-test";

    @Test
    public void bloqueMemeAvecLeBonMotDePasse() {
        String email = inscrire();
        for (int i = 0; i < 5; i++) {
            connecter(email, "mauvais-mot-de-passe").statusCode(401);
        }
        int attente = Integer.parseInt(connecter(email, MDP).statusCode(429).extract().header("Retry-After"));
        assertTrue(attente > 0 && attente <= 900, "Retry-After : " + attente);
        // la casse et les espaces ne contournent pas la limite
        connecter(" " + email.toUpperCase(), MDP).statusCode(429);
        // les autres clients ne sont pas touches
        connecter(inscrire(), MDP).statusCode(200);
    }

    @Test
    public void uneConnexionReussieRemetLeCompteurAZero() {
        String email = inscrire();
        for (int tour = 0; tour < 2; tour++) {
            for (int i = 0; i < 4; i++) {
                connecter(email, "mauvais-mot-de-passe").statusCode(401);
            }
            connecter(email, MDP).statusCode(200);
        }
    }

    /** Sinon le 429 dirait quels emails existent. */
    @Test
    public void unEmailInconnuEstBloqueDeLaMemeFacon() {
        String inconnu = "inconnu-" + UUID.randomUUID() + "@exemple.tn";
        for (int i = 0; i < 5; i++) {
            connecter(inconnu, MDP).statusCode(401);
        }
        connecter(inconnu, MDP).statusCode(429);
    }

    private String inscrire() {
        String email = "limite-" + UUID.randomUUID() + "@exemple.tn";
        given().contentType(ContentType.JSON).body(Map.of("email", email, "motDePasse", MDP))
                .post("/api/auth/register").then().statusCode(201);
        return email;
    }

    private ValidatableResponse connecter(String email, String mdp) {
        return given().contentType(ContentType.JSON).body(Map.of("email", email, "motDePasse", mdp))
                .post("/api/auth/login").then();
    }
}
