package enit.tour.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;

import enit.tour.exceptions.RefusMetierException;
import enit.tour.exceptions.ResultatIncertainException;
import enit.tour.exceptions.ServiceIndisponibleException;

/** Un jeton ou un certificat refuse ne doit jamais etre pris pour un refus metier ou un resultat incertain. */
public class ClientResilientJetonTest {

    /** Donne "ancien", puis "nouveau" apres un remplacement. */
    static class Jetons extends JetonService {
        final AtomicInteger remplacements = new AtomicInteger();
        boolean authArrete;

        Jetons() {
            super("", "", Optional.empty(), null, Duration.ofSeconds(1));
        }

        @Override
        public String obtenir() {
            return "ancien";
        }

        @Override
        public String remplacer(String refuse) throws ServiceIndisponibleException {
            remplacements.incrementAndGet();
            if (authArrete) {
                throw new ServiceIndisponibleException("auth-service indisponible");
            }
            return "nouveau";
        }
    }

    private final Jetons jetons = new Jetons();
    private final List<String> recus = Collections.synchronizedList(new ArrayList<>());
    private HttpServer serveur;

    /** Repond aux appels successifs avec ces codes (le dernier est repete). */
    private ClientResilient client(int... codes) throws Exception {
        serveur = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        serveur.createContext("/", ex -> {
            recus.add(ex.getRequestHeaders().getFirst("Authorization"));
            // ce petit serveur ferme la connexion apres chaque reponse : l'annoncer evite sa reutilisation
            ex.getResponseHeaders().add("Connection", "close");
            ex.sendResponseHeaders(codes[Math.min(recus.size(), codes.length) - 1], -1);
            ex.close();
        });
        serveur.start();
        return new ClientResilient("test", "http://localhost:" + serveur.getAddress().getPort(), 2000, 3, 1,
                new Disjoncteur(3, 60000), jetons);
    }

    @AfterEach
    void arreter() {
        serveur.stop(0);
    }

    @Test
    public void chaqueAppelPorteLeJeton() throws Exception {
        client(200).post("/x");
        assertEquals(List.of("Bearer ancien"), recus);
    }

    @Test
    public void unJetonRefuseEstRemplaceUneFoisPuisLAppelEstRejoue() throws Exception {
        client(401, 200).post("/x");
        assertEquals(List.of("Bearer ancien", "Bearer nouveau"), recus);
    }

    @Test
    public void deuxRefusDeJetonDonnentServiceIndisponible() throws Exception {
        ClientResilient c = client(401);
        assertThrows(ServiceIndisponibleException.class, () -> c.post("/x"));
        assertEquals(2, recus.size());
        assertEquals(1, jetons.remplacements.get());
    }

    @Test
    public void authServiceArretePendantLeRemplacement() throws Exception {
        jetons.authArrete = true;
        ClientResilient c = client(401);
        assertThrows(ServiceIndisponibleException.class, () -> c.post("/x"));
        assertEquals(1, recus.size());
    }

    @Test
    public void lesRefusDeJetonNOuvrentPasLeCircuit() throws Exception {
        ClientResilient c = client(401, 401, 401, 401, 401, 401, 401, 401, 200);
        for (int i = 0; i < 4; i++) {
            assertThrows(ServiceIndisponibleException.class, () -> c.post("/x"));
        }
        c.post("/x");
        assertEquals(9, recus.size());
    }

    @Test
    public void un403EstUnRefusSansRemplacementDuJeton() throws Exception {
        ClientResilient c = client(403);
        assertThrows(RefusMetierException.class, () -> c.post("/x"));
        assertEquals(0, jetons.remplacements.get());
    }

    /** Le premier paiement (500) a peut-etre eu lieu : le resultat doit rester incertain. */
    @Test
    public void unResultatIncertainLeResteMemeSiLeJetonEstEnsuiteRefuse() throws Exception {
        jetons.authArrete = true;
        ClientResilient c = client(500, 401);
        assertThrows(ResultatIncertainException.class, () -> c.postIdempotent("/x", "{}", "cle"));
    }

    @Test
    public void unCertificatInconnuDonneServiceIndisponibleSansRienEnvoyer(@TempDir Path dossier) throws Exception {
        serveur = serveurInconnu(dossier);
        ClientResilient c = new ClientResilient("test", "https://localhost:" + serveur.getAddress().getPort(),
                2000, 3, 1, new Disjoncteur(3, 60000), jetons);
        assertThrows(ServiceIndisponibleException.class, () -> c.post("/x"));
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
