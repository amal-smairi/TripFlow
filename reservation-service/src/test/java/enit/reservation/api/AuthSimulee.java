package enit.reservation.api;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Set;

import org.eclipse.microprofile.config.ConfigProvider;
import org.jose4j.jwk.JsonWebKey;
import org.jose4j.jwk.RsaJsonWebKey;

import com.sun.net.httpserver.HttpServer;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.smallrye.jwt.build.Jwt;

/** Remplace auth-service dans les tests : publie une cle publique et signe de vrais jetons. */
public class AuthSimulee implements QuarkusTestResourceLifecycleManager {

    private HttpServer serveur;

    @Override
    public Map<String, String> start() {
        try {
            KeyPair cles = nouvellesCles();
            RsaJsonWebKey jwk = new RsaJsonWebKey((RSAPublicKey) cles.getPublic());
            jwk.setKeyId("test");
            byte[] corps = ("{\"keys\":[" + jwk.toJson(JsonWebKey.OutputControlLevel.PUBLIC_ONLY) + "]}")
                    .getBytes(StandardCharsets.UTF_8);
            serveur = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            serveur.createContext("/api/auth/jwks", ex -> {
                ex.getResponseHeaders().add("Content-Type", "application/json");
                ex.sendResponseHeaders(200, corps.length);
                ex.getResponseBody().write(corps);
                ex.close();
            });
            serveur.start();
            return Map.of("auth.url", "http://localhost:" + serveur.getAddress().getPort(),
                    "test.cle", Base64.getEncoder().encodeToString(cles.getPrivate().getEncoded()));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void stop() {
        if (serveur != null) {
            serveur.stop(0);
        }
    }

    /** Toutes les requetes RestAssured suivantes portent ce jeton (null : aucun jeton). */
    static void utiliser(String jeton) {
        // remis a null d'abord : RequestSpecBuilder reprend sinon l'en-tete du jeton precedent
        RestAssured.requestSpecification = null;
        if (jeton != null) {
            RestAssured.requestSpecification = new RequestSpecBuilder()
                    .addHeader("Authorization", "Bearer " + jeton).build();
        }
    }

    static String jeton(String sujet, String... roles) {
        return signer(sujet, "tripflow-auth", Instant.now().plusSeconds(300), cle(), roles);
    }

    static String jetonExpire(String sujet, String... roles) {
        return signer(sujet, "tripflow-auth", Instant.now().minusSeconds(3600), cle(), roles);
    }

    static String jetonAutreEmetteur(String sujet, String... roles) {
        return signer(sujet, "inconnu", Instant.now().plusSeconds(300), cle(), roles);
    }

    /** Bien forme, mais signe avec une autre cle que celle d'auth-service. */
    static String jetonFalsifie(String sujet, String... roles) {
        return signer(sujet, "tripflow-auth", Instant.now().plusSeconds(300), nouvellesCles().getPrivate(), roles);
    }

    private static String signer(String sujet, String emetteur, Instant expiration, PrivateKey cle,
            String... roles) {
        return Jwt.issuer(emetteur).audience("tripflow").subject(sujet).upn(sujet).groups(Set.of(roles))
                .issuedAt(expiration.minusSeconds(900)).expiresAt(expiration).jws().keyId("test").sign(cle);
    }

    private static PrivateKey cle() {
        try {
            String cle = ConfigProvider.getConfig().getValue("test.cle", String.class);
            return KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(cle)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static KeyPair nouvellesCles() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            return g.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
