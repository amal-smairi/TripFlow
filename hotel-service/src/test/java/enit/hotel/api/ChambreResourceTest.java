package enit.hotel.api;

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

/** Verifie que la V1 (/api/chambres) fonctionne toujours comme avant. */
@QuarkusTest
@QuarkusTestResource(AuthSimulee.class)
public class ChambreResourceTest {

    @BeforeEach
    void connecter() {
        AuthSimulee.utiliser(AuthSimulee.jeton("test", "ADMIN", "SERVICE"));
    }

    @Test
    public void crudAndRoomOperations() {
        String type = type();
        String id = given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(chambre(type, 2, 1))
                .when().post("/api/chambres")
                .then().statusCode(200)
                .body("type", equalTo(type))
                .body("nombreDispo", equalTo(1))
                .extract().path("id");

        given()
                .when().get("/api/chambres")
                .then().statusCode(200)
                .body("type", hasItem(type));

        given()
                .when().get("/api/chambres/" + id)
                .then().statusCode(200)
                .body("id", equalTo(id));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post("/api/chambres/" + id + "/reserver")
                .then().statusCode(200)
                .body("nombreDispo", equalTo(0));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post("/api/chambres/" + id + "/reserver")
                .then().statusCode(400)
                .contentType(containsString("text/plain"));

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when().post("/api/chambres/" + id + "/liberer")
                .then().statusCode(200)
                .body("nombreDispo", equalTo(1));

        Map<String, Object> updated = chambre(type, 3, 2);
        updated.put("id", id);
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(updated)
                .when().put("/api/chambres")
                .then().statusCode(200)
                .body("capacite", equalTo(3));

        given()
                .when().delete("/api/chambres/" + id)
                .then().statusCode(204);

        given()
                .when().get("/api/chambres/" + id)
                .then().statusCode(404)
                .contentType(containsString("text/plain"));
    }

    @Test
    public void invalidCreateReturns400ThroughExceptionMapper() {
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body(chambre("", 2, 1))
                .when().post("/api/chambres")
                .then().statusCode(400)
                .contentType(containsString("text/plain"));
    }

    private String type() {
        return "simple-" + UUID.randomUUID();
    }

    private Map<String, Object> chambre(String type, int capacite, int nombreDispo) {
        Map<String, Object> chambre = new HashMap<>();
        chambre.put("type", type);
        chambre.put("capacite", capacite);
        chambre.put("nombreDispo", nombreDispo);
        return chambre;
    }
}
