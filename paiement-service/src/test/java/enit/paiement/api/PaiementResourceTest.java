package enit.paiement.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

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
public class PaiementResourceTest {

    @BeforeEach
    void connecter() {
        AuthSimulee.utiliser(AuthSimulee.jeton("test", "ADMIN", "SERVICE"));
    }

    @Test
    public void paiementPuisRemboursements() {
        String compte = compte(100);
        String reservation = UUID.randomUUID().toString();
        String cle = cle();

        String id = payer(compte, reservation, 60, "SOLDE_COMPTE", cle)
                .statusCode(201).body("statut", equalTo("REUSSI")).extract().path("id");
        payer(compte, reservation, 60, "SOLDE_COMPTE", cle).statusCode(200).body("id", equalTo(id));
        payer(compte, reservation, 60, "SOLDE_COMPTE", cle()).statusCode(409);
        solde(compte, 40);

        String r1 = cle();
        rembourser(id, "{\"montant\":20}", r1).statusCode(201);
        rembourser(id, "{\"montant\":20}", r1).statusCode(200);
        rembourser(id, "{\"montant\":41}", cle()).statusCode(400);
        rembourser(id, "{}", cle()).statusCode(201);
        solde(compte, 100);

        given().when().get("/api/paiements/" + id + "/statut")
                .then().statusCode(200).body("statut", equalTo("REMBOURSE"));
        given().when().get("/api/paiements/" + id + "/remboursements")
                .then().statusCode(200).body("$", hasSize(2));
        given().queryParam("paiementId", id).when().get("/api/transactions")
                .then().statusCode(200).body("$", hasSize(3));
    }

    @Test
    public void listesEtRefus() {
        String compte = compte(10);
        String reservation = UUID.randomUUID().toString();

        payer(compte, reservation, 50, "SOLDE_COMPTE", cle()).statusCode(201).body("statut", equalTo("REFUSE"));
        payer(compte, reservation, 50, "VIREMENT", cle()).statusCode(201).body("statut", equalTo("EN_ATTENTE"));
        payer(compte, reservation, 50, "CARTE", null).statusCode(400);
        payer(compte, reservation, -1, "CARTE", cle()).statusCode(400);

        given().when().get("/api/paiements/compte/" + compte).then().statusCode(200).body("$", hasSize(2));
        given().when().get("/api/paiements/reservation/" + reservation)
                .then().statusCode(200).body("$", hasSize(2));
        given().when().get("/api/paiements/" + UUID.randomUUID()).then().statusCode(404);
        solde(compte, 10);
    }

    @Test
    public void debitHistoriqueCompatibleEtIdempotent() {
        String compte = compte(100);
        String cle = cle();
        for (int i = 0; i < 2; i++) {
            given().contentType(MediaType.APPLICATION_JSON).header("Idempotency-Key", cle).queryParam("montant", 30)
                    .when().post("/api/comptes/" + compte + "/debiter")
                    .then().statusCode(200);
        }
        solde(compte, 70);
    }

    private String compte(int solde) {
        Map<String, Object> corps = new HashMap<>();
        corps.put("numero", "CPT-" + UUID.randomUUID());
        corps.put("solde", solde);
        return given().contentType(MediaType.APPLICATION_JSON).body(corps)
                .when().post("/api/comptes").then().statusCode(200).extract().path("id");
    }

    private ValidatableResponse payer(String compte, String reservation, int montant, String methode, String cle) {
        Map<String, Object> corps = new HashMap<>();
        corps.put("compteId", compte);
        corps.put("reservationId", reservation);
        corps.put("montant", montant);
        corps.put("methodePaiement", methode);
        io.restassured.specification.RequestSpecification q = given().contentType(MediaType.APPLICATION_JSON);
        if (cle != null) {
            q.header("Idempotency-Key", cle);
        }
        return q.body(corps).when().post("/api/paiements").then();
    }

    private ValidatableResponse rembourser(String paiement, String corps, String cle) {
        return given().contentType(MediaType.APPLICATION_JSON).header("Idempotency-Key", cle).body(corps)
                .when().post("/api/paiements/" + paiement + "/remboursements").then();
    }

    private void solde(String compte, int attendu) {
        given().queryParam("montant", attendu).when().get("/api/comptes/" + compte + "/solde")
                .then().statusCode(200).body("suffisant", equalTo(true));
        given().queryParam("montant", attendu + 1).when().get("/api/comptes/" + compte + "/solde")
                .then().statusCode(200).body("suffisant", equalTo(false));
    }

    private String cle() {
        return UUID.randomUUID().toString();
    }
}
