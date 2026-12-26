package enit.auth.api;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.transaction.UserTransaction;

import org.junit.jupiter.api.Test;

import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

@QuarkusTest
public class MotDePasseOublieTest {

    private static final String ANCIEN = "ancien-mot-de-passe";
    private static final String NOUVEAU = "nouveau-mot-de-passe";
    private static final Pattern CODE = Pattern.compile("(?m)^[A-Za-z0-9_-]{43}$");

    @Inject
    MockMailbox boite;
    @Inject
    EntityManager em;
    @Inject
    UserTransaction tx;

    @Test
    public void leCodeChangeLeMotDePasseEtFermeLesSessions() throws Exception {
        String email = inscrire();
        String session = connecter(email, ANCIEN).statusCode(200).extract().path("refreshToken");
        String code = demander(email, 1);

        reinitialiser(code, NOUVEAU).statusCode(204);
        connecter(email, ANCIEN).statusCode(401);
        connecter(email, NOUVEAU).statusCode(200);
        poster("refresh", Map.of("refreshToken", session)).statusCode(401);
        // le code ne sert qu'une fois
        reinitialiser(code, "encore-un-mot-de-passe").statusCode(400);
    }

    @Test
    public void tantQueLeCodeNEstPasUtiliseRienNeChange() throws Exception {
        String email = inscrire();
        demander(email, 1);
        connecter(email, ANCIEN).statusCode(200);
    }

    @Test
    public void unEmailInconnuDonneLaMemeReponseSansEnvoi() throws Exception {
        String inconnu = "inconnu-" + UUID.randomUUID() + "@exemple.tn";
        String connu = inscrire();
        String a = poster("forgot-password", Map.of("email", inconnu)).statusCode(202).extract().asString();
        String b = poster("forgot-password", Map.of("email", connu)).statusCode(202).extract().asString();
        assertEquals(a, b);
        attendre(connu, 1);
        assertTrue(boite.getMessagesSentTo(inconnu) == null || boite.getMessagesSentTo(inconnu).isEmpty());
    }

    @Test
    public void unMotDePasseRefuseNeConsommePasLeCode() throws Exception {
        String email = inscrire();
        String code = demander(email, 1);
        reinitialiser(code, "court").statusCode(400);
        reinitialiser(code, NOUVEAU).statusCode(204);
    }

    @Test
    public void unNouveauCodeRemplaceLePrecedent() throws Exception {
        String email = inscrire();
        String premier = demander(email, 1);
        String second = demander(email, 2);
        assertNotEquals(premier, second);
        reinitialiser(premier, NOUVEAU).statusCode(400);
        reinitialiser(second, NOUVEAU).statusCode(204);
    }

    @Test
    public void codeExpireInconnuOuAbsent() throws Exception {
        String email = inscrire();
        String code = demander(email, 1);
        tx.begin();
        int modifies = em.createQuery("update JetonReinitialisation set expireLe = :hier where utilisateurId = "
                + "(select u.id from Utilisateur u where u.email = :e)")
                .setParameter("hier", Instant.now().minusSeconds(60)).setParameter("e", email).executeUpdate();
        tx.commit();
        assertEquals(1, modifies);
        reinitialiser(code, NOUVEAU).statusCode(400);
        reinitialiser("inconnu", NOUVEAU).statusCode(400);
        poster("reset-password", Map.of("motDePasse", NOUVEAU)).statusCode(400);
        given().contentType(ContentType.JSON).post("/api/auth/forgot-password").then().statusCode(400);
    }

    @Test
    public void leCodeNEstPasEnregistreEnClair() throws Exception {
        String code = demander(inscrire(), 1);
        tx.begin();
        Number n = (Number) em.createNativeQuery("select count(*) from JetonsReinitialisation where empreinte = ?")
                .setParameter(1, code).getSingleResult();
        tx.rollback();
        assertEquals(0, n.intValue());
    }

    @Test
    public void unCodeUtiliseEnParalleleNeSertQuUneFois() throws Exception {
        String code = demander(inscrire(), 1);
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Future<Integer>> codes = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String mdp = NOUVEAU + i;
            codes.add(pool.submit(() -> reinitialiser(code, mdp).extract().statusCode()));
        }
        int reussis = 0;
        for (Future<Integer> c : codes) {
            reussis += c.get() == 204 ? 1 : 0;
        }
        pool.shutdown();
        assertEquals(1, reussis);
    }

    @Test
    public void lesDemandesSontLimitees() {
        String inconnu = "limite-" + UUID.randomUUID() + "@exemple.tn";
        for (int i = 0; i < 5; i++) {
            poster("forgot-password", Map.of("email", inconnu)).statusCode(202);
        }
        poster("forgot-password", Map.of("email", inconnu)).statusCode(429);
    }

    private String inscrire() {
        String email = "oubli-" + UUID.randomUUID() + "@exemple.tn";
        poster("register", Map.of("email", email, "motDePasse", ANCIEN)).statusCode(201);
        return email;
    }

    /** Demande un code et le lit dans le n-ieme email recu. */
    private String demander(String email, int n) throws Exception {
        poster("forgot-password", Map.of("email", email)).statusCode(202);
        Matcher m = CODE.matcher(attendre(email, n).getText());
        assertTrue(m.find(), "code absent de l'email");
        return m.group();
    }

    /** L'envoi se fait en arriere-plan. */
    private Mail attendre(String email, int n) throws Exception {
        for (int i = 0; i < 100; i++) {
            List<Mail> recus = boite.getMessagesSentTo(email);
            if (recus != null && recus.size() >= n) {
                return recus.get(n - 1);
            }
            Thread.sleep(50);
        }
        throw new AssertionError("email non recu");
    }

    private ValidatableResponse connecter(String email, String mdp) {
        return poster("login", Map.of("email", email, "motDePasse", mdp));
    }

    private ValidatableResponse reinitialiser(String code, String mdp) {
        return poster("reset-password", Map.of("code", code, "motDePasse", mdp));
    }

    private ValidatableResponse poster(String action, Map<String, ?> corps) {
        return given().contentType(ContentType.JSON).body(corps).post("/api/auth/" + action).then();
    }
}
