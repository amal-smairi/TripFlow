package enit.paiement.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

@QuarkusTest
@QuarkusTestResource(AuthSimulee.class)
public class AnnulationTest {

    @BeforeEach
    void connecter() {
        AuthSimulee.utiliser(AuthSimulee.jeton("test", "ADMIN", "SERVICE"));
    }

    private String compte() {
        return given().contentType(ContentType.JSON)
                .body("{\"numero\":\"A-" + UUID.randomUUID() + "\",\"solde\":1000}")
                .post("/api/comptes").then().statusCode(200).extract().path("id");
    }

    private io.restassured.response.Response payer(String compte, UUID reservation) {
        return given().contentType(ContentType.JSON).header("Idempotency-Key", "paiement-" + reservation)
                .body("{\"compteId\":\"" + compte + "\",\"reservationId\":\"" + reservation
                        + "\",\"montant\":300,\"methodePaiement\":\"SOLDE_COMPTE\"}")
                .post("/api/paiements");
    }

    private void annuler(String compte, UUID reservation) {
        given().queryParam("compteId", compte)
                .post("/api/paiements/reservation/" + reservation + "/annulation").then().statusCode(200);
    }

    private void solde(String compte) {
        given().get("/api/comptes/" + compte).then().body("solde", equalTo(1000.0f));
    }

    @Test
    public void annulerDeuxFoisNeRembourseQuUneFois() {
        String compte = compte();
        UUID reservation = UUID.randomUUID();
        payer(compte, reservation).then().statusCode(201);
        annuler(compte, reservation);
        annuler(compte, reservation);
        solde(compte);
    }

    @Test
    public void paiementArriveApresAnnulationEstRefuse() {
        String compte = compte();
        UUID reservation = UUID.randomUUID();
        annuler(compte, reservation);
        payer(compte, reservation).then().statusCode(409);
    }
}