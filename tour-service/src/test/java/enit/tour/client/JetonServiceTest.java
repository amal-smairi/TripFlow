package enit.tour.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpServer;

import enit.tour.exceptions.ServiceIndisponibleException;

/** Obtention, cache et renouvellement du jeton SERVICE, contre un petit serveur HTTP. */
public class JetonServiceTest {

    private final AtomicInteger demandes = new AtomicInteger();
    private volatile String dernierCorps;
    private volatile int code = 200;
    private volatile long dureeS = 900;
    private HttpServer auth;

    @BeforeEach
    void demarrer() throws Exception {
        auth = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        auth.createContext("/api/auth/service-token", ex -> {
            dernierCorps = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] r = ("{\"accessToken\":\"jeton-" + demandes.incrementAndGet() + "\",\"expiresIn\":" + dureeS + "}")
                    .getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(code, r.length);
            ex.getResponseBody().write(r);
            ex.close();
        });
        auth.start();
    }

    @AfterEach
    void arreter() {
        auth.stop(0);
    }

    private JetonService jetons(Optional<String> secret, Path fichier) {
        return new JetonService("http://localhost:" + auth.getAddress().getPort(), "tour-service", secret, fichier,
                Duration.ofSeconds(2));
    }

    @Test
    public void leJetonEstGardeEnMemoire() throws Exception {
        JetonService j = jetons(Optional.of("s3cret"), null);
        assertEquals("jeton-1", j.obtenir());
        assertEquals("jeton-1", j.obtenir());
        assertEquals(1, demandes.get());
        assertTrue(dernierCorps.contains("s3cret") && dernierCorps.contains("tour-service"));
    }

    @Test
    public void unJetonPresqueExpireEstRenouvele() throws Exception {
        dureeS = 20; // sous la marge de 30 s
        JetonService j = jetons(Optional.of("s"), null);
        assertEquals("jeton-1", j.obtenir());
        assertEquals("jeton-2", j.obtenir());
    }

    @Test
    public void vingtAppelsRefusesEnMemeTempsNeDemandentQuUnJeton() throws Exception {
        JetonService j = jetons(Optional.of("s"), null);
        String refuse = j.obtenir();
        ExecutorService pool = Executors.newFixedThreadPool(20);
        List<Future<String>> resultats = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            resultats.add(pool.submit(() -> j.remplacer(refuse)));
        }
        for (Future<String> f : resultats) {
            assertEquals("jeton-2", f.get());
        }
        pool.shutdown();
        assertEquals(2, demandes.get());
    }

    @Test
    public void leSecretEstLuDansLeFichierDesQuIlExiste(@TempDir Path dossier) throws Exception {
        Path fichier = dossier.resolve("s.secret");
        JetonService j = jetons(Optional.empty(), fichier);
        assertThrows(ServiceIndisponibleException.class, j::obtenir);
        Files.write(fichier, "secret-du-fichier\n".getBytes(StandardCharsets.UTF_8));
        assertEquals("jeton-1", j.obtenir());
        assertTrue(dernierCorps.contains("\"secret-du-fichier\""));
    }

    @Test
    public void secretRefusePuisRetablissement() throws Exception {
        code = 401;
        JetonService j = jetons(Optional.of("mauvais"), null);
        assertThrows(ServiceIndisponibleException.class, j::obtenir);
        code = 200;
        assertEquals("jeton-2", j.obtenir());
    }

    @Test
    public void authServiceArrete() {
        JetonService j = jetons(Optional.of("s"), Paths.get("absent"));
        auth.stop(0);
        assertThrows(ServiceIndisponibleException.class, j::obtenir);
    }
}
