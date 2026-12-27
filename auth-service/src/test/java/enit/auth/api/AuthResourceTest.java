package enit.auth.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.transaction.UserTransaction;

import org.junit.jupiter.api.Test;

import enit.auth.service.Secrets;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.smallrye.jwt.build.Jwt;

@QuarkusTest
public class AuthResourceTest {

    private static final String MDP = "motdepasse-de-test";

    @Inject
    Secrets secrets;
    @Inject
    EntityManager em;
    @Inject
    UserTransaction tx;

    @Test
    public void inscriptionConnexionPuisMoi() {
        String email = email();
        inscrire(email, MDP).statusCode(201)
                .body("email", equalTo(email)).body("role", equalTo("CLIENT"))
                .body("id", notNullValue()).body("motDePasse", nullValue());

        ValidatableResponse r = connecter(email.toUpperCase(), MDP).statusCode(200)
                .header("Cache-Control", containsString("no-store"))
                .body("tokenType", equalTo("Bearer")).body("expiresIn", equalTo(900));
        moi(r.extract().path("accessToken")).statusCode(200)
                .body("email", equalTo(email)).body("role", equalTo("CLIENT"));
    }

    @Test
    public void refuseLesInscriptionsInvalides() {
        String email = email();
        inscrire("pas-un-email", MDP).statusCode(400);
        inscrire(null, MDP).statusCode(400);
        inscrire(email, "court").statusCode(400);
        inscrire(email, null).statusCode(400);
        inscrire(email, "x".repeat(73)).statusCode(400);
        given().contentType(ContentType.JSON).post("/api/auth/register").then().statusCode(400);

        inscrire(email, MDP).statusCode(201);
        inscrire(" " + email.toUpperCase(), MDP).statusCode(409);
    }

    /** Le role envoye par l'appelant est ignore : personne ne s'inscrit comme ADMIN. */
    @Test
    public void inscriptionNePeutPasDonnerLeRoleAdmin() {
        poster("register", Map.of("email", email(), "motDePasse", MDP, "role", "ADMIN"))
                .statusCode(201).body("role", equalTo("CLIENT"));
    }

    @Test
    public void mauvaisMotDePasseEtEmailInconnuDonnentLaMemeReponse() {
        String email = email();
        inscrire(email, MDP).statusCode(201);
        String faux = connecter(email, "mauvais-mot-de-passe").statusCode(401).extract().asString();
        String inconnu = connecter(email(), MDP).statusCode(401).extract().asString();
        assertEquals(faux, inconnu);
        connecter(email, null).statusCode(401);
    }

    @Test
    public void motDePasseEtJetonNeSontPasEnregistresEnClair() throws Exception {
        String email = email();
        String jeton = session(email);
        tx.begin();
        try {
            String mdp = (String) em.createNativeQuery("select motDePasse from Utilisateurs where email = ?")
                    .setParameter(1, email).getSingleResult();
            assertTrue(mdp.startsWith("$2"), "bcrypt attendu");
            Number trouves = (Number) em
                    .createNativeQuery("select count(*) from JetonsRafraichissement where empreinte = ?")
                    .setParameter(1, jeton).getSingleResult();
            assertEquals(0, trouves.intValue());
        } finally {
            tx.rollback();
        }
    }

    @Test
    public void rafraichirDonneDeNouveauxJetons() {
        String ancien = session(email());
        ValidatableResponse r = rafraichir(ancien).statusCode(200);
        assertNotEquals(ancien, r.extract().path("refreshToken"));
        moi(r.extract().path("accessToken")).statusCode(200);
        rafraichir(r.extract().path("refreshToken")).statusCode(200);
    }

    @Test
    public void reutiliserUnJetonFermeLaSession() {
        String ancien = session(email());
        String nouveau = rafraichir(ancien).statusCode(200).extract().path("refreshToken");
        rafraichir(ancien).statusCode(401);
        // le jeton legitime est ferme lui aussi
        rafraichir(nouveau).statusCode(401);
    }

    @Test
    public void unJetonUtiliseEnParalleleNeSertQuUneFois() throws Exception {
        String jeton = session(email());
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<Integer>> codes = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            codes.add(pool.submit(() -> rafraichir(jeton).extract().statusCode()));
        }
        int reussis = 0;
        for (Future<Integer> c : codes) {
            reussis += c.get() == 200 ? 1 : 0;
        }
        pool.shutdown();
        assertEquals(1, reussis);
    }

    @Test
    public void jetonDeRafraichissementExpireInconnuOuAbsent() throws Exception {
        String jeton = session(email());
        tx.begin();
        em.createQuery("update JetonRafraichissement set expireLe = :hier where empreinte = :e")
                .setParameter("hier", Instant.now().minusSeconds(86400))
                .setParameter("e", sha256(jeton)).executeUpdate();
        tx.commit();
        rafraichir(jeton).statusCode(401);
        rafraichir("inconnu").statusCode(401);
        poster("refresh", Map.of()).statusCode(401);
    }

    @Test
    public void deconnexionFermeSeulementCetteSession() {
        String email = email();
        String a = session(email);
        String b = connecter(email, MDP).extract().path("refreshToken");
        deconnecter(a).statusCode(204);
        rafraichir(a).statusCode(401);
        rafraichir(b).statusCode(200);
        deconnecter(a).statusCode(204);
        deconnecter("inconnu").statusCode(204);
    }

    @Test
    public void moiRefuseLesJetonsAbsentsExpiresOuFalsifies() {
        String id = UUID.randomUUID().toString();
        given().get("/api/auth/me").then().statusCode(401);
        moi("n-importe-quoi").statusCode(401);
        // expire depuis une heure (au-dela de la tolerance d'horloge)
        moi(Jwt.issuer("tripflow-auth").audience("tripflow").subject(id).upn("x").groups("CLIENT")
                .issuedAt(Instant.now().minusSeconds(7200)).expiresAt(Instant.now().minusSeconds(3600))
                .jws().keyId(secrets.getCleId()).sign(secrets.getClePrivee())).statusCode(401);
        moi(Jwt.issuer("autre").audience("tripflow").subject(id).upn("x").groups("CLIENT").expiresIn(60)
                .jws().keyId(secrets.getCleId()).sign(secrets.getClePrivee())).statusCode(401);

        String jeton = connecterNouveau();
        String[] parties = jeton.split("\\.");
        String signature = (parties[2].charAt(0) == 'A' ? "B" : "A") + parties[2].substring(1);
        moi(parties[0] + "." + parties[1] + "." + signature).statusCode(401);
        // un jeton de service n'est pas une personne
        String service = jetonService("tour-service", secret("tour-service")).extract().path("accessToken");
        moi(service).statusCode(403);
    }

    @Test
    public void jetonDeServiceDemandeLeBonSecret() {
        jetonService("tour-service", secret("tour-service")).statusCode(200)
                .body("accessToken", notNullValue()).body("refreshToken", nullValue());
        jetonService("tour-service", secret("reservation-service")).statusCode(401);
        jetonService("tour-service", null).statusCode(401);
        jetonService("inconnu", "x").statusCode(401);
        jetonService(null, null).statusCode(401);
    }

    @Test
    public void jwksNePublieQueLaClePublique() {
        given().get("/api/auth/jwks").then().statusCode(200)
                .body("keys", hasSize(1)).body("keys[0].kty", equalTo("RSA"))
                .body("keys[0].kid", equalTo(secrets.getCleId()))
                .body("keys[0].d", nullValue()).body("keys[0].p", nullValue())
                .body(not(containsString("\"d\"")));
    }

    @Test
    public void adminCreeAuDemarrageEtSecretsPrives() throws Exception {
        String mdp = lire("admin.password");
        String jeton = connecter("admin@tripflow.local", mdp).statusCode(200).extract().path("accessToken");
        moi(jeton).body("role", equalTo("ADMIN"));
        for (String f : new String[] { "", "admin.password", "cle-privee.b64", "tour-service.secret" }) {
            Path p = Paths.get("target/auth-test", f);
            if (p.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                assertFalse(Files.getPosixFilePermissions(p).stream()
                        .anyMatch(x -> !x.name().startsWith("OWNER")), f + " est lisible par d'autres");
            }
        }
    }

    // --- outils ---

    private String email() {
        return "client-" + UUID.randomUUID() + "@exemple.tn";
    }

    /** Inscrit et connecte un client ; renvoie son refreshToken. */
    private String session(String email) {
        inscrire(email, MDP).statusCode(201);
        return connecter(email, MDP).statusCode(200).extract().path("refreshToken");
    }

    private String connecterNouveau() {
        String email = email();
        inscrire(email, MDP).statusCode(201);
        return connecter(email, MDP).extract().path("accessToken");
    }

    private ValidatableResponse inscrire(String email, String mdp) {
        return poster("register", identifiants(email, mdp));
    }

    private ValidatableResponse connecter(String email, String mdp) {
        return poster("login", identifiants(email, mdp));
    }

    private ValidatableResponse rafraichir(String jeton) {
        return poster("refresh", Map.of("refreshToken", jeton));
    }

    private ValidatableResponse deconnecter(String jeton) {
        return poster("logout", Map.of("refreshToken", jeton));
    }

    private ValidatableResponse jetonService(String service, String secret) {
        Map<String, Object> m = new java.util.HashMap<>();
        m.put("service", service);
        m.put("secret", secret);
        return poster("service-token", m);
    }

    private static Map<String, Object> identifiants(String email, String mdp) {
        Map<String, Object> m = new java.util.HashMap<>();
        m.put("email", email);
        m.put("motDePasse", mdp);
        return m;
    }

    private ValidatableResponse poster(String action, Map<String, ?> corps) {
        return given().contentType(ContentType.JSON).body(corps).post("/api/auth/" + action).then();
    }

    private ValidatableResponse moi(String jeton) {
        return given().header("Authorization", "Bearer " + jeton).get("/api/auth/me").then();
    }

    private String secret(String service) {
        return lire(service + ".secret");
    }

    private String lire(String fichier) {
        try {
            return new String(Files.readAllBytes(Paths.get("target/auth-test", fichier))).trim();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static String sha256(String s) throws Exception {
        StringBuilder r = new StringBuilder();
        for (byte b : java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8"))) {
            r.append(String.format("%02x", b));
        }
        return r.toString();
    }
}
