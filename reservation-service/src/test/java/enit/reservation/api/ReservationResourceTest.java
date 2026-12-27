package enit.reservation.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

@QuarkusTest
@QuarkusTestResource(AuthSimulee.class)
public class ReservationResourceTest {

    private static final String URL = "/api/reservations";

    private final UUID amal = UUID.randomUUID();
    private final UUID eya = UUID.randomUUID();
    private final String corps = "{\"volId\":\"" + UUID.randomUUID() + "\",\"chambreId\":\"" + UUID.randomUUID()
            + "\",\"compteId\":\"" + UUID.randomUUID() + "\",\"montant\":300}";

    @Test
    public void sansJetonOuAvecUnJetonInvalide() {
        for (String jeton : new String[] { null, AuthSimulee.jetonExpire(amal.toString(), "CLIENT"),
                AuthSimulee.jetonFalsifie(amal.toString(), "CLIENT"),
                AuthSimulee.jetonAutreEmetteur(amal.toString(), "CLIENT") }) {
            AuthSimulee.utiliser(jeton);
            given().get(URL).then().statusCode(401);
            reserver("x").statusCode(401);
        }
    }

    @Test
    public void chaqueClientNeVoitQueSesReservations() {
        client(eya);
        String autre = reserver(UUID.randomUUID().toString()).statusCode(202).extract().path("id");
        client(amal);
        String cle = UUID.randomUUID().toString();
        String sienne = reserver(cle).statusCode(202).extract().path("id");
        reserver(cle).statusCode(202).body("id", equalTo(sienne));

        given().get(URL).then().statusCode(200).body("id", contains(sienne));
        given().get(URL + "/" + sienne).then().statusCode(200);
        given().get(URL + "/" + autre).then().statusCode(403);

        client(eya);
        reserver(cle).statusCode(409);

        AuthSimulee.utiliser(AuthSimulee.jeton(UUID.randomUUID().toString(), "ADMIN"));
        given().get(URL).then().statusCode(200).body("id", hasItem(sienne));
        reserver("y").statusCode(403);
    }

    private void client(UUID id) {
        AuthSimulee.utiliser(AuthSimulee.jeton(id.toString(), "CLIENT"));
    }

    private ValidatableResponse reserver(String cle) {
        return given().contentType(ContentType.JSON).header("Idempotency-Key", cle).body(corps).post(URL).then();
    }
}
