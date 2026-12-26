package enit.vol.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.ws.rs.core.MediaType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
@QuarkusTestResource(AuthSimulee.class)
public class VolResourceTest {

    @BeforeEach
    void connecter() {
        AuthSimulee.utiliser(AuthSimulee.jeton("test", "ADMIN", "SERVICE"));
    }

    @Test
    public void crudAndSeatOperations() {
        String numero = numero();
        String id = given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(vol(numero, 2))
                .when().post("/api/vols")
                .then().statusCode(200)
                .body("numero", equalTo(numero))
                .body("nombreDispo", equalTo(2))
                .extract().path("id");

        given()
                .when().get("/api/vols")
                .then().statusCode(200)
                .body("numero", hasItem(numero));

        given()
                .when().get("/api/vols/" + id)
                .then().statusCode(200)
                .body("id", equalTo(id));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post("/api/vols/" + id + "/reserver")
                .then().statusCode(200)
                .body("nombreDispo", equalTo(1));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post("/api/vols/" + id + "/liberer")
                .then().statusCode(200)
                .body("nombreDispo", equalTo(2));

        Map<String, Object> updatedVol = vol(numero, 3);
        updatedVol.put("id", id);
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(updatedVol)
                .when().put("/api/vols")
                .then().statusCode(200)
                .body("nombreDispo", equalTo(3));

        given()
                .when().delete("/api/vols/" + id)
                .then().statusCode(204);

        given()
                .when().get("/api/vols/" + id)
                .then().statusCode(404)
                .contentType(containsString("text/plain"));
    }

    @Test
    public void rejectsDuplicateNumeroAndClientSuppliedId() {
        String numero = numero();
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(vol(numero, 1))
                .when().post("/api/vols")
                .then().statusCode(200);

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(vol(numero, 1))
                .when().post("/api/vols")
                .then().statusCode(400)
                .contentType(containsString("text/plain"));

        String secondNumero = numero();
        String secondId = given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(vol(secondNumero, 1))
                .when().post("/api/vols")
                .then().statusCode(200)
                .extract().path("id");
        Map<String, Object> duplicateUpdate = vol(numero, 1);
        duplicateUpdate.put("id", secondId);
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(duplicateUpdate)
                .when().put("/api/vols")
                .then().statusCode(400)
                .contentType(containsString("text/plain"));

        Map<String, Object> withId = vol(numero(), 1);
        withId.put("id", UUID.randomUUID().toString());
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(withId)
                .when().post("/api/vols")
                .then().statusCode(400)
                .contentType(containsString("text/plain"));
    }

    @Test
    public void missingUpdateReturnsNotFoundAndMissingDeleteIsIgnored() {
        Map<String, Object> missingVol = vol(numero(), 1);
        missingVol.put("id", UUID.randomUUID().toString());
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(missingVol)
                .when().put("/api/vols")
                .then().statusCode(404)
                .contentType(containsString("text/plain"));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().delete("/api/vols/" + UUID.randomUUID())
                .then().statusCode(204);
    }

    @Test
    public void rejectsBlankNumeroAndNegativeAvailabilityOnCreateAndUpdate() {
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(vol(" ", 1))
                .when().post("/api/vols")
                .then().statusCode(400)
                .contentType(containsString("text/plain"));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(vol(numero(), -1))
                .when().post("/api/vols")
                .then().statusCode(400);

        String id = given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(vol(numero(), 1))
                .when().post("/api/vols")
                .then().statusCode(200)
                .extract().path("id");

        Map<String, Object> invalidUpdate = vol(numero(), -1);
        invalidUpdate.put("id", id);
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(invalidUpdate)
                .when().put("/api/vols")
                .then().statusCode(400)
                .contentType(containsString("text/plain"));
    }

    @Test
    public void reservationFailsWhenNoSeatsAreAvailable() {
        String id = given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(vol(numero(), 0))
                .when().post("/api/vols")
                .then().statusCode(200)
                .extract().path("id");

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post("/api/vols/" + id + "/reserver")
                .then().statusCode(400)
                .contentType(containsString("text/plain"));
    }

    @Test
    public void releaseDoesNotOverflowIntegerAvailability() {
        String id = given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(vol(numero(), Integer.MAX_VALUE))
                .when().post("/api/vols")
                .then().statusCode(200)
                .extract().path("id");

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post("/api/vols/" + id + "/liberer")
                .then().statusCode(400)
                .contentType(containsString("text/plain"));
    }

    private String numero() {
        return "TF-" + UUID.randomUUID();
    }

    private Map<String, Object> vol(String numero, int nombreDispo) {
        Map<String, Object> vol = new HashMap<>();
        vol.put("numero", numero);
        vol.put("nombreDispo", nombreDispo);
        return vol;
    }
}
