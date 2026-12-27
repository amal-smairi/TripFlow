package enit.reservation.saga;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyStore;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;

import enit.reservation.domain.Reservation;

/** Un jeton refuse vaut INJOIGNABLE (a reessayer), jamais REFUS. */
public class PartenairesHttpTest {

    static class Jetons extends JetonService {
        boolean authArrete;

        Jetons() {
            super("", "", Optional.empty(), null, Duration.ofSeconds(1));
        }

        @Override
        public String obtenir() throws JetonIndisponibleException {
            if (authArrete) {
                throw new JetonIndisponibleException("arrete");
            }
            return "ancien";
        }

        @Override
        public String remplacer(String refuse) {
            return "nouveau";
        }
    }

    private final Jetons jetons = new Jetons();
    private final List<String> recus = Collections.synchronizedList(new ArrayList<>());
    private final List<String> urls = Collections.synchronizedList(new ArrayList<>());
    private HttpServer serveur;

    private Resultat appeler(Operation op, int... codes) throws Exception {
        serveur = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        serveur.createContext("/", ex -> {
            recus.add(ex.getRequestHeaders().getFirst("Authorization"));
            urls.add(ex.getRequestURI().toString());
            // ce petit serveur ferme la connexion apres chaque reponse : l'annoncer evite sa reutilisation
            ex.getResponseHeaders().add("Connection", "close");
            ex.sendResponseHeaders(codes[Math.min(recus.size(), codes.length) - 1], -1);
            ex.close();
        });
        serveur.start();
        String url = "http://localhost:" + serveur.getAddress().getPort();
        Reservation r = new Reservation();
        r.setVolId(UUID.randomUUID());
        r.setCompteId(UUID.randomUUID());
        r.setClientId(new UUID(1, 2));
        r.setMontant(new BigDecimal("300"));
        return new PartenairesHttp(url, url, url, Duration.ofSeconds(2), jetons).appeler(op, r);
    }

    @AfterEach
    void arreter() {
        serveur.stop(0);
    }

    @Test
    public void leJetonRefuseEstRemplacePuisLAppelRejoue() throws Exception {
        assertEquals(Resultat.OK, appeler(Operation.RESERVER_VOL, 401, 200));
        assertEquals(List.of("Bearer ancien", "Bearer nouveau"), recus);
    }

    @Test
    public void deuxRefusDeJetonSontAReessayer() throws Exception {
        assertEquals(Resultat.INJOIGNABLE, appeler(Operation.LIBERER_VOL, 401));
        assertEquals(2, recus.size());
    }

    @Test
    public void sansJetonAucunAppelNePart() throws Exception {
        jetons.authArrete = true;
        assertEquals(Resultat.INJOIGNABLE, appeler(Operation.RESERVER_VOL, 200));
        assertEquals(0, recus.size());
    }

    @Test
    public void leDebitIndiqueLeClientEtUn403EstUnRefus() throws Exception {
        assertEquals(Resultat.REFUS, appeler(Operation.PAYER, 403));
        assertTrue(urls.get(0).endsWith("&clientId=" + new UUID(1, 2)), urls.get(0));
    }

    @Test
    public void unCertificatInconnuEstAReessayer(@TempDir Path dossier) throws Exception {
        serveur = serveurInconnu(dossier);
        String url = "https://localhost:" + serveur.getAddress().getPort();
        Reservation r = new Reservation();
        r.setVolId(UUID.randomUUID());
        assertEquals(Resultat.INJOIGNABLE, new PartenairesHttp(url, url, url, Duration.ofSeconds(2), jetons)
                .appeler(Operation.RESERVER_VOL, r));
        assertEquals(0, recus.size());
    }

    /** Serveur HTTPS dont le certificat, tout juste cree, n'est connu de personne. */
    private HttpsServer serveurInconnu(Path dossier) throws Exception {
        Path p12 = dossier.resolve("inconnu.p12");
        Process p = new ProcessBuilder(Paths.get(System.getProperty("java.home"), "bin", "keytool").toString(),
                "-genkeypair", "-alias", "x", "-keyalg", "RSA", "-dname", "CN=localhost", "-storetype", "PKCS12",
                "-keystore", p12.toString(), "-storepass", "de-test").inheritIO().start();
        assertEquals(0, p.waitFor());
        KeyStore k = KeyStore.getInstance("PKCS12");
        try (InputStream s = Files.newInputStream(p12)) {
            k.load(s, "de-test".toCharArray());
        }
        KeyManagerFactory f = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        f.init(k, "de-test".toCharArray());
        SSLContext c = SSLContext.getInstance("TLS");
        c.init(f.getKeyManagers(), null, null);
        HttpsServer s = HttpsServer.create(new InetSocketAddress("localhost", 0), 0);
        s.setHttpsConfigurator(new HttpsConfigurator(c));
        s.createContext("/", ex -> {
            recus.add("recu");
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        s.start();
        return s;
    }
}
