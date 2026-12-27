package enit.auth.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;

/** La page Swagger UI et la description de l'API sont publiees et completes. */
@QuarkusTest
public class SwaggerTest {

    @Test
    public void laPageSwaggerEstPublique() {
        given().get("/q/swagger-ui/").then().statusCode(200).body(containsString("swagger-ui"));
    }

    @Test
    public void toutesLesOperationsSontDecrites() {
        given().queryParam("format", "json").get("/q/openapi").then().statusCode(200)
                .body("paths['/api/auth/register'].post.responses", hasKey("409"))
                .body("paths['/api/auth/login'].post.responses", hasKey("429"))
                .body("paths['/api/auth/refresh'].post.responses", hasKey("401"))
                .body("paths['/api/auth/logout'].post.responses", hasKey("204"))
                .body("paths['/api/auth/forgot-password'].post.responses", hasKey("202"))
                .body("paths['/api/auth/reset-password'].post.responses", hasKey("400"))
                .body("paths['/api/auth/service-token'].post.responses", hasKey("401"))
                .body("paths['/api/auth/jwks'].get", notNullValue());
    }

    /** Le bouton Authorize accepte un jeton, et seule /me en demande un. */
    @Test
    public void leBoutonAuthorizeEstDisponible() {
        given().queryParam("format", "json").get("/q/openapi").then()
                .body("components.securitySchemes.SecurityScheme.scheme", equalTo("bearer"))
                .body("paths['/api/auth/me'].get.security", notNullValue())
                .body("paths['/api/auth/login'].post.security", nullValue());
    }
}
