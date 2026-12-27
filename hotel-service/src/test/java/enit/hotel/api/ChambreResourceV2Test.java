package enit.hotel.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.ws.rs.core.MediaType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;

@QuarkusTest
@QuarkusTestResource(AuthSimulee.class)
public class ChambreResourceV2Test {

    @BeforeEach
    void connecter() {
        AuthSimulee.utiliser(AuthSimulee.jeton("test", "ADMIN", "SERVICE"));
    }

    private static final String URL = "/api/v2/chambres";

    @Test
    public void createReturns201WithLocationThenGetByIdAndList() {
        String type = type();
        Response created = given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(chambre(type, 2, 3))
                .when().post(URL)
                .then().statusCode(201)
                .body("type", equalTo(type))
                .body("capacite", equalTo(2))
                .body("nombreDispo", equalTo(3))
                .extract().response();
        String id = created.path("id");
        assertTrue(created.header("Location").endsWith(URL + "/" + id),
                "en-tete Location inattendu : " + created.header("Location"));

        given()
                .when().get(URL + "/" + id)
                .then().statusCode(200)
                .body("id", equalTo(id))
                .body("type", equalTo(type));

        given()
                .when().get(URL)
                .then().statusCode(200)
                .body("id", hasItem(id));
    }

    @Test
    public void getUnknownIdReturns404() {
        given()
                .when().get(URL + "/" + UUID.randomUUID())
                .then().statusCode(404)
                .contentType(containsString("text/plain"));
    }

    @Test
    public void invalidCreateReturns400() {
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(chambre(" ", 2, 1))
                .when().post(URL)
                .then().statusCode(400)
                .contentType(containsString("text/plain"))
                .body(containsString("type"));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(chambre(type(), 0, 1))
                .when().post(URL)
                .then().statusCode(400)
                .contentType(containsString("text/plain"))
                .body(containsString("capacite"));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(chambre(type(), 2, -1))
                .when().post(URL)
                .then().statusCode(400)
                .contentType(containsString("text/plain"))
                .body(containsString("negatif"));

        Map<String, Object> withId = chambre(type(), 2, 1);
        withId.put("id", UUID.randomUUID().toString());
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(withId)
                .when().post(URL)
                .then().statusCode(400)
                .contentType(containsString("text/plain"));
    }

    @Test
    public void reserveUntilZeroThenReserveFailsAndReleaseAddsOne() {
        String id = create(chambre(type(), 2, 2));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post(URL + "/" + id + "/reserver")
                .then().statusCode(200)
                .body("nombreDispo", equalTo(1));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post(URL + "/" + id + "/reserver")
                .then().statusCode(200)
                .body("nombreDispo", equalTo(0));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post(URL + "/" + id + "/reserver")
                .then().statusCode(400)
                .contentType(containsString("text/plain"));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post(URL + "/" + id + "/liberer")
                .then().statusCode(200)
                .body("nombreDispo", equalTo(1));
    }

    @Test
    public void reserveAndReleaseOnUnknownIdReturn404() {
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post(URL + "/" + UUID.randomUUID() + "/reserver")
                .then().statusCode(404);

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post(URL + "/" + UUID.randomUUID() + "/liberer")
                .then().statusCode(404);
    }

    @Test
    public void releaseDoesNotOverflowIntegerAvailability() {
        String id = create(chambre(type(), 2, Integer.MAX_VALUE));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post(URL + "/" + id + "/liberer")
                .then().statusCode(400)
                .contentType(containsString("text/plain"));
    }

    @Test
    public void updateReturns200Or404Or400AndDeleteReturns204() {
        String id = create(chambre(type(), 2, 1));

        Map<String, Object> updated = chambre("suite", 4, 5);
        updated.put("id", id);
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(updated)
                .when().put(URL)
                .then().statusCode(200)
                .body("type", equalTo("suite"))
                .body("capacite", equalTo(4))
                .body("nombreDispo", equalTo(5));

        Map<String, Object> invalid = chambre("suite", 0, 5);
        invalid.put("id", id);
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(invalid)
                .when().put(URL)
                .then().statusCode(400)
                .contentType(containsString("text/plain"));

        Map<String, Object> missing = chambre("suite", 2, 1);
        missing.put("id", UUID.randomUUID().toString());
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(missing)
                .when().put(URL)
                .then().statusCode(404)
                .contentType(containsString("text/plain"));

        given()
                .when().delete(URL + "/" + id)
                .then().statusCode(204);

        given()
                .when().get(URL + "/" + id)
                .then().statusCode(404);
    }

    private String create(Map<String, Object> chambre) {
        return given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(chambre)
                .when().post(URL)
                .then().statusCode(201)
                .extract().path("id");
    }

    private String type() {
        return "double-" + UUID.randomUUID();
    }

    private Map<String, Object> chambre(String type, int capacite, int nombreDispo) {
        Map<String, Object> chambre = new HashMap<>();
        chambre.put("type", type);
        chambre.put("capacite", capacite);
        chambre.put("nombreDispo", nombreDispo);
        return chambre;
    }
}
