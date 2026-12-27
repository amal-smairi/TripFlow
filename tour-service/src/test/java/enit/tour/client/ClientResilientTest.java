package enit.tour.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import enit.tour.exceptions.RefusMetierException;
import enit.tour.exceptions.ResultatIncertainException;
import enit.tour.exceptions.ServiceIndisponibleException;

/** Tests du timeout, du retry et du circuit breaker contre un vrai petit serveur HTTP. */
public class ClientResilientTest {

    private final AtomicInteger recus = new AtomicInteger();

    private HttpServer serveur(int code, long delaiMs) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        s.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        }));
        s.createContext("/", ex -> {
            recus.incrementAndGet();
            try {
                Thread.sleep(delaiMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            // ce petit serveur ferme la connexion apres chaque reponse : l'annoncer evite sa reutilisation
            ex.getResponseHeaders().add("Connection", "close");
            ex.sendResponseHeaders(code, -1);
            ex.close();
        });
        s.start();
        return s;
    }

    private ClientResilient client(int port, int seuil, long ouvertureMs) {
        return new ClientResilient("test", "http://localhost:" + port, 300, 3, 10,
                new Disjoncteur(seuil, ouvertureMs), new JetonFixe());
    }

    /** Le jeton n'est pas le sujet de ces tests : voir JetonServiceTest. */
    static class JetonFixe extends JetonService {
        JetonFixe() {
            super("", "", Optional.empty(), null, Duration.ofSeconds(1));
        }

        @Override
        public String obtenir() {
            return "jeton";
        }
    }

    @Test
    public void refus4xxNEstPasReessaye() throws Exception {
        HttpServer s = serveur(400, 0);
        ClientResilient c = client(s.getAddress().getPort(), 3, 1000);
        assertThrows(RefusMetierException.class, () -> c.post("/x"));
        assertEquals(1, recus.get());
        s.stop(0);
    }

    @Test
    public void timeoutNEstPasReessayeCarLeResultatEstInconnu() throws Exception {
        HttpServer s = serveur(200, 1000);
        ClientResilient c = client(s.getAddress().getPort(), 3, 1000);
        assertThrows(ResultatIncertainException.class, () -> c.post("/x"));
        assertEquals(1, recus.get());
        s.stop(0);
    }

    @Test
    public void circuitSOuvrePuisSeReferme() throws Exception {
        int port;
        try (ServerSocket libre = new ServerSocket(0)) {
            port = libre.getLocalPort();
        }
        // personne n'ecoute : 3 essais echouent et ouvrent le circuit
        ClientResilient c = client(port, 3, 400);
        assertThrows(ServiceIndisponibleException.class, () -> c.post("/x"));

        HttpServer s = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        s.createContext("/", ex -> {
            recus.incrementAndGet();
            // ce petit serveur ferme la connexion apres chaque reponse : l'annoncer evite sa reutilisation
            ex.getResponseHeaders().add("Connection", "close");
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        s.start();
        // circuit ouvert : l'appel est refuse sans atteindre le serveur
        assertThrows(ServiceIndisponibleException.class, () -> c.post("/x"));
        assertEquals(0, recus.get());

        Thread.sleep(450);
        c.post("/x");
        c.post("/x");
        assertEquals(2, recus.get());
        s.stop(0);
    }
}
