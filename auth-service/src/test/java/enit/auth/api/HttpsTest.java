package enit.auth.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyStore;
import java.util.Map;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.TrustManagerFactory;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;

/** Memes reglages que "demarrer.sh https", avec un certificat cree par scripts/Certificats.java. */
@QuarkusTest
@TestProfile(HttpsTest.Profil.class)
public class HttpsTest {

    private static final Path TLS = Paths.get("target", "tls-test").toAbsolutePath();
    private static final int PORT = 8545;

    public static class Profil implements QuarkusTestProfile {
        @Override
        public String getConfigProfile() {
            return "https";
        }

        @Override
        public Map<String, String> getConfigOverrides() {
            try {
                Process p = new ProcessBuilder(Paths.get(System.getProperty("java.home"), "bin", "java").toString(),
                        "../scripts/Certificats.java", TLS.toString()).inheritIO().start();
                assertEquals(0, p.waitFor());
            } catch (IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
            return Map.of("quarkus.http.test-ssl-port", String.valueOf(PORT),
                    "quarkus.http.ssl.certificate.file", TLS.resolve("certificat.pem").toString(),
                    "quarkus.http.ssl.certificate.key-file", TLS.resolve("cle-privee.pem").toString(),
                    "auth.dossier", "target/auth-https",
                    "quarkus.datasource.jdbc.url", "jdbc:h2:mem:authhttps;DB_CLOSE_DELAY=-1",
                    "quarkus.hibernate-orm.database.generation", "drop-and-create");
        }
    }

    @Test
    public void repondEnHttpsAUnClientQuiConnaitLeCertificat() throws Exception {
        HttpResponse<String> r = HttpClient.newBuilder().sslContext(confiance()).build()
                .send(jwks("https", PORT), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, r.statusCode());
        assertTrue(r.body().contains("\"keys\""));
        assertTrue(r.sslSession().get().getProtocol().matches("TLSv1\\.[23]"));
    }

    @Test
    public void unClientQuiNeConnaitPasLeCertificatRefuseLaConnexion() {
        IOException e = assertThrows(IOException.class, () -> HttpClient.newHttpClient()
                .send(jwks("https", PORT), HttpResponse.BodyHandlers.ofString()));
        assertTrue(e.getCause() instanceof SSLHandshakeException, "cause : " + e.getCause());
    }

    @Test
    public void lePortHttpEstFerme() {
        assertThrows(ConnectException.class, () -> HttpClient.newHttpClient()
                .send(jwks("http", 8185), HttpResponse.BodyHandlers.ofString()));
    }

    @Test
    public void laClePriveeEstReserveeALUtilisateur() throws Exception {
        Path cle = TLS.resolve("cle-privee.pem");
        if (cle.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            assertFalse(Files.getPosixFilePermissions(cle).stream().anyMatch(x -> !x.name().startsWith("OWNER")));
        }
        assertFalse(Files.exists(TLS.resolve("temporaire.p12")));
    }

    private static HttpRequest jwks(String protocole, int port) {
        return HttpRequest.newBuilder(URI.create(protocole + "://localhost:" + port + "/api/auth/jwks")).build();
    }

    private static SSLContext confiance() throws Exception {
        KeyStore k = KeyStore.getInstance("JKS");
        try (InputStream s = Files.newInputStream(TLS.resolve("confiance.jks"))) {
            k.load(s, null);
        }
        TrustManagerFactory f = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        f.init(k);
        SSLContext c = SSLContext.getInstance("TLS");
        c.init(null, f.getTrustManagers(), null);
        return c;
    }
}
