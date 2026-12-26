package enit.hotel.api;

import static io.restassured.RestAssured.given;

import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/** Lecture publique, stock reserve a ADMIN, reserver/liberer reserves a SERVICE (V1 et V2). */
@QuarkusTest
@QuarkusTestResource(AuthSimulee.class)
public class SecuriteTest {

    @ParameterizedTest
    @ValueSource(strings = { "/api/chambres", "/api/v2/chambres" })
    public void lectureSansJeton(String url) {
        String id = creer(url);
        AuthSimulee.utiliser(null);
        given().get(url).then().statusCode(200);
        given().get(url + "/" + id).then().statusCode(200);
    }

    @ParameterizedTest
    @ValueSource(strings = { "/api/chambres", "/api/v2/chambres" })
    public void ecritureSansJetonDonne401(String url) {
        String id = creer(url);
        AuthSimulee.utiliser(null);
        verifier(url, id, 401, 401);
    }

    @ParameterizedTest
    @ValueSource(strings = { "/api/chambres", "/api/v2/chambres" })
    public void chaqueRoleResteDansSonDomaine(String url) {
        String id = creer(url);
        AuthSimulee.utiliser(AuthSimulee.jeton("client", "CLIENT"));
        verifier(url, id, 403, 403);
        AuthSimulee.utiliser(AuthSimulee.jeton("tour-service", "SERVICE"));
        verifier(url, id, 403, 200);
        AuthSimulee.utiliser(AuthSimulee.jeton("admin", "ADMIN"));
        given().contentType(ContentType.JSON).post(url + "/" + id + "/reserver").then().statusCode(403);
        given().contentType(ContentType.JSON).post(url + "/" + id + "/liberer").then().statusCode(403);
        given().delete(url + "/" + id).then().statusCode(204);
    }

    @ParameterizedTest
    @ValueSource(strings = { "/api/chambres", "/api/v2/chambres" })
    public void jetonsInvalidesDonnent401(String url) {
        String id = creer(url);
        for (String jeton : new String[] { "n-importe-quoi", AuthSimulee.jetonExpire("a", "ADMIN", "SERVICE"),
                AuthSimulee.jetonFalsifie("a", "ADMIN", "SERVICE"),
                AuthSimulee.jetonAutreEmetteur("a", "ADMIN", "SERVICE") }) {
            AuthSimulee.utiliser(jeton);
            verifier(url, id, 401, 401);
        }
    }

    private String creer(String url) {
        AuthSimulee.utiliser(AuthSimulee.jeton("admin", "ADMIN"));
        return given().contentType(ContentType.JSON).body(corps()).post(url).then().extract().path("id");
    }

    private void verifier(String url, String id, int codeStock, int codeSaga) {
        given().contentType(ContentType.JSON).body(corps()).post(url).then().statusCode(codeStock);
        given().contentType(ContentType.JSON).body(corps()).put(url).then().statusCode(codeStock);
        given().delete(url + "/" + id).then().statusCode(codeStock);
        given().contentType(ContentType.JSON).post(url + "/" + id + "/reserver").then().statusCode(codeSaga);
        given().contentType(ContentType.JSON).post(url + "/" + id + "/liberer").then().statusCode(codeSaga);
    }

    private String corps() {
        return "{\"type\":\"s-" + UUID.randomUUID() + "\",\"capacite\":2,\"nombreDispo\":2}";
    }
}
