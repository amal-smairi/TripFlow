package enit.paiement.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/** Chaque client ne voit que ses comptes ; seule la saga (SERVICE) paie, et jamais avec le compte d'un autre. */
@QuarkusTest
@QuarkusTestResource(AuthSimulee.class)
public class SecuriteTest {

    private final UUID amal = UUID.randomUUID();
    private final UUID eya = UUID.randomUUID();

    @Test
    public void sansJetonOuAvecUnJetonInvalide() {
        String compte = compte(amal);
        for (String jeton : new String[] { null, "n-importe-quoi",
                AuthSimulee.jetonExpire(amal.toString(), "CLIENT", "ADMIN", "SERVICE"),
                AuthSimulee.jetonFalsifie(amal.toString(), "CLIENT", "ADMIN", "SERVICE"),
                AuthSimulee.jetonAutreEmetteur(amal.toString(), "CLIENT", "ADMIN", "SERVICE") }) {
            AuthSimulee.utiliser(jeton);
            for (String url : new String[] { "/api/comptes", "/api/comptes/" + compte, "/api/paiements",
                    "/api/remboursements", "/api/transactions" }) {
                given().get(url).then().statusCode(401);
            }
            payer(compte, amal).statusCode(401);
            debiter(compte, amal).statusCode(401);
        }
    }

    @Test
    public void unClientNeVoitQueSesComptes() {
        String sien = compte(amal);
        String autre = compte(eya);
        String numeroAutre = given().get("/api/comptes/" + autre).then().extract().path("numero");
        client(amal);
        given().get("/api/comptes").then().statusCode(200).body("id", contains(sien));
        given().get("/api/comptes/" + sien).then().statusCode(200);
        given().queryParam("montant", 1).get("/api/comptes/" + sien + "/solde").then().statusCode(200);
        given().get("/api/comptes/" + autre).then().statusCode(403);
        given().get("/api/comptes/numero/" + numeroAutre).then().statusCode(403);
        given().queryParam("montant", 1).get("/api/comptes/" + autre + "/solde").then().statusCode(403);
        given().get("/api/paiements/compte/" + autre).then().statusCode(403);
        given().queryParam("compteId", autre).get("/api/transactions").then().statusCode(403);
        given().get("/api/transactions").then().statusCode(403);
        given().queryParam("compteId", sien).get("/api/transactions").then().statusCode(200).body("$", hasSize(1));
    }

    @Test
    public void unClientNePeutPasChangerSonSoldeNiPayerDirectement() {
        String compte = compte(amal);
        client(amal);
        given().contentType(ContentType.JSON).body("{\"numero\":\"X\",\"solde\":9}")
                .post("/api/comptes").then().statusCode(403);
        given().contentType(ContentType.JSON).body("{\"id\":\"" + compte + "\",\"numero\":\"X\",\"solde\":9}")
                .put("/api/comptes").then().statusCode(403);
        given().contentType(ContentType.JSON).queryParam("montant", 9)
                .post("/api/comptes/" + compte + "/crediter").then().statusCode(403);
        given().delete("/api/comptes/" + compte).then().statusCode(403);
        debiter(compte, amal).statusCode(403);
        payer(compte, amal).statusCode(403);
        given().queryParam("compteId", compte)
                .post("/api/paiements/reservation/" + UUID.randomUUID() + "/annulation").then().statusCode(403);
    }

    @Test
    public void laSagaNePaieQuAvecLeCompteDuClient() {
        String compte = compte(amal);
        service();
        payer(compte, eya).statusCode(403);
        payer(compte, null).statusCode(403);
        debiter(compte, eya).statusCode(403);
        debiter(compte, amal).statusCode(200);
        String paiement = payer(compte, amal).statusCode(201).body("statut", equalTo("REUSSI"))
                .extract().path("id");

        client(amal);
        for (String suite : new String[] { "", "/statut", "/remboursements", "/remboursements/total" }) {
            given().get("/api/paiements/" + paiement + suite).then().statusCode(200);
        }
        given().contentType(ContentType.JSON).header("Idempotency-Key", "r-" + paiement).body("{}")
                .post("/api/paiements/" + paiement + "/remboursements").then().statusCode(403);
        // les refus n'ont rien debite : 1000 - 10 - 10
        given().get("/api/comptes/" + compte).then().body("solde", equalTo(980.0f));
        client(eya);
        for (String suite : new String[] { "", "/statut", "/remboursements", "/remboursements/total" }) {
            given().get("/api/paiements/" + paiement + suite).then().statusCode(403);
        }
    }

    @Test
    public void unCompteSansProprietaireNePaiePourAucunClient() {
        String compte = compte(null);
        service();
        payer(compte, amal).statusCode(403);
    }

    @Test
    public void modifierUnCompteSansPreciserLeProprietaireLeConserve() {
        String compte = compte(amal);
        given().contentType(ContentType.JSON)
                .body("{\"id\":\"" + compte + "\",\"numero\":\"M-" + compte + "\",\"solde\":5}")
                .put("/api/comptes").then().statusCode(200).body("proprietaireId", equalTo(amal.toString()));
    }

    private void client(UUID id) {
        AuthSimulee.utiliser(AuthSimulee.jeton(id.toString(), "CLIENT"));
    }

    private void service() {
        AuthSimulee.utiliser(AuthSimulee.jeton("tour-service", "SERVICE"));
    }

    /** Cree par un ADMIN, qui reste connecte. */
    private String compte(UUID proprietaire) {
        AuthSimulee.utiliser(AuthSimulee.jeton("admin", "ADMIN"));
        return given().contentType(ContentType.JSON)
                .body("{\"numero\":\"S-" + UUID.randomUUID() + "\",\"solde\":1000"
                        + (proprietaire == null ? "" : ",\"proprietaireId\":\"" + proprietaire + "\"") + "}")
                .post("/api/comptes").then().statusCode(200).extract().path("id");
    }

    private ValidatableResponse payer(String compte, UUID client) {
        UUID reservation = UUID.randomUUID();
        return given().contentType(ContentType.JSON).header("Idempotency-Key", "p-" + reservation)
                .body("{\"compteId\":\"" + compte + "\",\"reservationId\":\"" + reservation
                        + "\",\"montant\":10,\"methodePaiement\":\"SOLDE_COMPTE\""
                        + (client == null ? "" : ",\"clientId\":\"" + client + "\"") + "}")
                .post("/api/paiements").then();
    }

    private ValidatableResponse debiter(String compte, UUID client) {
        return given().contentType(ContentType.JSON).queryParam("montant", 10).queryParam("clientId", client)
                .post("/api/comptes/" + compte + "/debiter").then();
    }
}
