package enit.paiement.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.ws.rs.core.MediaType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;

@QuarkusTest
@QuarkusTestResource(AuthSimulee.class)
public class CompteResourceTest {

    @BeforeEach
    void connecter() {
        AuthSimulee.utiliser(AuthSimulee.jeton("test", "ADMIN", "SERVICE"));
    }

    @Test
    public void crudCompte() {
        String numero = numero();
        String id = creer(numero, 100).statusCode(200)
                .body("numero", equalTo(numero))
                .extract().path("id");

        given().when().get("/api/comptes")
                .then().statusCode(200)
                .body("numero", hasItem(numero));

        given().when().get("/api/comptes/" + id)
                .then().statusCode(200)
                .body("id", equalTo(id));

        given().when().get("/api/comptes/numero/" + numero)
                .then().statusCode(200)
                .body("id", equalTo(id));

        Map<String, Object> modifie = compte(numero, 250);
        modifie.put("id", id);
        verifierSolde(given().contentType(MediaType.APPLICATION_JSON).body(modifie)
                .when().put("/api/comptes").then(), 250);

        given().when().delete("/api/comptes/" + id)
                .then().statusCode(204);

        given().when().get("/api/comptes/" + id)
                .then().statusCode(404);
    }

    @Test
    public void crediterEtDebiter() {
        String id = creer(numero(), 100).statusCode(200).extract().path("id");

        verifierSolde(operation(id, "crediter", 50), 150);
        verifierSolde(operation(id, "debiter", 30), 120);

        operation(id, "debiter", 500).statusCode(400);
        operation(id, "crediter", 0).statusCode(400);
        operation(id, "debiter", -10).statusCode(400);

        // le solde n'a pas change apres les operations refusees
        verifierSolde(given().when().get("/api/comptes/" + id).then(), 120);
    }

    @Test
    public void refuseLesComptesInvalides() {
        String numero = numero();
        creer(numero, 10).statusCode(200);

        creer(numero, 10).statusCode(400);
        creer(" ", 10).statusCode(400);
        creer(numero(), -1).statusCode(400);
    }

    @Test
    public void compteInexistant() {
        operation(UUID.randomUUID().toString(), "debiter", 10).statusCode(404);
    }

    private ValidatableResponse creer(String numero, int solde) {
        return given().contentType(MediaType.APPLICATION_JSON).body(compte(numero, solde))
                .when().post("/api/comptes").then();
    }

    private ValidatableResponse operation(String id, String action, int montant) {
        return given().contentType(MediaType.APPLICATION_JSON).queryParam("montant", montant)
                .when().post("/api/comptes/" + id + "/" + action).then();
    }

    private void verifierSolde(ValidatableResponse reponse, double attendu) {
        double solde = reponse.statusCode(200).extract().jsonPath().getDouble("solde");
        assertEquals(attendu, solde, 0.001);
    }

    private String numero() {
        return "CPT-" + UUID.randomUUID();
    }

    private Map<String, Object> compte(String numero, int solde) {
        Map<String, Object> compte = new HashMap<>();
        compte.put("numero", numero);
        compte.put("solde", solde);
        return compte;
    }
}
