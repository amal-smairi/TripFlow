package enit.tour.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;

/** Qui peut reserver, consulter et annuler. */
@QuarkusTest
@QuarkusTestResource(AuthSimulee.class)
public class ReservationTourResourceTest {

    private static final String URL = "/api/v1/tours";

    private final UUID amal = UUID.randomUUID();
    private final UUID eya = UUID.randomUUID();
    private final String corps = "{\"volId\":\"" + UUID.randomUUID() + "\",\"chambreId\":\"" + UUID.randomUUID()
            + "\",\"compteId\":\"" + UUID.randomUUID() + "\",\"montant\":300}";

    @Test
    public void sansJetonOuAvecUnJetonInvalide() {
        for (String jeton : new String[] { null, "n-importe-quoi",
                AuthSimulee.jetonExpire(amal.toString(), "CLIENT"),
                AuthSimulee.jetonFalsifie(amal.toString(), "CLIENT"),
                AuthSimulee.jetonAutreEmetteur(amal.toString(), "CLIENT") }) {
            AuthSimulee.utiliser(jeton);
            reserver(null).statusCode(401);
            given().get(URL).then().statusCode(401);
            given().get(URL + "/" + UUID.randomUUID()).then().statusCode(401);
            annuler(UUID.randomUUID().toString()).statusCode(401);
        }
    }

    @Test
    public void chaqueClientNeVoitEtNAnnuleQueSesReservations() {
        client(eya);
        String autre = reserver(null).statusCode(201).extract().path("id");
        client(amal);
        String sienne = reserver(null).statusCode(201)
                .body("clientId", equalTo(amal.toString())).body("statut", equalTo("CONFIRMEE"))
                .extract().path("id");

        given().get(URL).then().statusCode(200).body("id", contains(sienne));
        given().get(URL + "/" + sienne).then().statusCode(200);
        given().get(URL + "/" + autre).then().statusCode(403);
        annuler(autre).statusCode(403);
        annuler(sienne).statusCode(200).body("statut", equalTo("ANNULEE"));

        // le refus n'a rien annule
        client(eya);
        given().get(URL + "/" + autre).then().statusCode(200).body("statut", equalTo("CONFIRMEE"));
        given().get(URL + "/" + UUID.randomUUID()).then().statusCode(404);
        annuler(UUID.randomUUID().toString()).statusCode(404);
    }

    @Test
    public void adminVoitEtAnnuleToutMaisNeReservePas() {
        client(amal);
        String a = reserver(null).extract().path("id");
        client(eya);
        String b = reserver(null).extract().path("id");
        AuthSimulee.utiliser(AuthSimulee.jeton(UUID.randomUUID().toString(), "ADMIN"));
        given().get(URL).then().statusCode(200).body("id", hasItems(a, b));
        annuler(a).statusCode(200);
        reserver(null).statusCode(403);
    }

    @Test
    public void unServiceNEstPasUnClient() {
        AuthSimulee.utiliser(AuthSimulee.jeton("reservation-service", "SERVICE"));
        given().get(URL).then().statusCode(403);
        reserver(null).statusCode(403);
    }

    @Test
    public void uneCleDIdempotenceNeDonnePasLaReservationDUnAutre() {
        String cle = UUID.randomUUID().toString();
        client(amal);
        String id = reserver(cle).statusCode(201).extract().path("id");
        reserver(cle).statusCode(200).body("id", equalTo(id));
        client(eya);
        reserver(cle).statusCode(409);
    }

    @Test
    public void leClientIdVientDuJetonEtNonDeLaDemande() {
        client(amal);
        given().contentType(ContentType.JSON)
                .body(corps.replace("}", ",\"clientId\":\"" + eya + "\"}"))
                .post(URL).then().statusCode(201).body("clientId", equalTo(amal.toString()));
    }

    private void client(UUID id) {
        AuthSimulee.utiliser(AuthSimulee.jeton(id.toString(), "CLIENT"));
    }

    private ValidatableResponse reserver(String cle) {
        RequestSpecification q = given().contentType(ContentType.JSON).body(corps);
        if (cle != null) {
            q.header("Idempotency-Key", cle);
        }
        return q.post(URL).then();
    }

    private ValidatableResponse annuler(String id) {
        return given().contentType(ContentType.JSON).post(URL + "/" + id + "/annuler").then();
    }
}
