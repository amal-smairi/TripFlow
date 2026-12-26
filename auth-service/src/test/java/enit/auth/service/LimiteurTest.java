package enit.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import enit.auth.exceptions.TropDEssaisException;

/** Tests du compteur d'essais seul, avec une horloge simulee : pas besoin de demarrer Quarkus. */
public class LimiteurTest {

    static class HorlogeSimulee extends Clock {
        Instant maintenant = Instant.parse("2026-01-01T00:00:00Z");

        @Override
        public Instant instant() {
            return maintenant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId z) {
            return this;
        }
    }

    private final HorlogeSimulee horloge = new HorlogeSimulee();
    private final Limiteur limiteur = new Limiteur(3, Duration.ofMinutes(15), horloge);

    private void essayer(String cle, int fois) throws TropDEssaisException {
        for (int i = 0; i < fois; i++) {
            limiteur.essayer(cle);
        }
    }

    @Test
    public void bloqueApresLeMaximumPuisSeDebloque() throws Exception {
        essayer("a", 3);
        horloge.maintenant = horloge.maintenant.plusSeconds(300);
        TropDEssaisException e = assertThrows(TropDEssaisException.class, () -> limiteur.essayer("a"));
        assertEquals(600, e.getAttenteS());
        horloge.maintenant = horloge.maintenant.plusSeconds(600);
        essayer("a", 3);
    }

    @Test
    public void insisterPendantLeBlocageNeLeProlongePas() throws Exception {
        essayer("a", 3);
        horloge.maintenant = horloge.maintenant.plusSeconds(899);
        assertThrows(TropDEssaisException.class, () -> limiteur.essayer("a"));
        horloge.maintenant = horloge.maintenant.plusSeconds(1);
        limiteur.essayer("a");
    }

    @Test
    public void lesClesSontIndependantes() throws Exception {
        essayer("a", 3);
        essayer("b", 3);
        assertThrows(TropDEssaisException.class, () -> limiteur.essayer("a"));
    }

    @Test
    public void unEssaiReussiNeComptePas() throws Exception {
        for (int i = 0; i < 10; i++) {
            limiteur.essayer("a");
            limiteur.rendre("a");
        }
        essayer("a", 2);
        limiteur.oublier("a");
        essayer("a", 3);
    }

    @Test
    public void lesCompteursExpiresSontSupprimes() throws Exception {
        for (int i = 0; i < 100; i++) {
            limiteur.essayer("cle-" + i);
        }
        horloge.maintenant = horloge.maintenant.plusSeconds(900);
        limiteur.essayer("a");
        assertEquals(1, limiteur.taille());
    }

    @Test
    public void desEssaisSimultanesNeDepassentPasLeMaximum() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(20);
        List<Future<Boolean>> essais = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            essais.add(pool.submit(() -> {
                try {
                    limiteur.essayer("a");
                    return true;
                } catch (TropDEssaisException e) {
                    return false;
                }
            }));
        }
        int acceptes = 0;
        for (Future<Boolean> e : essais) {
            acceptes += e.get() ? 1 : 0;
        }
        pool.shutdown();
        assertEquals(3, acceptes);
    }

    /** Un mot de passe essaye sur beaucoup d'emails est arrete par la limite de l'adresse IP. */
    @Test
    public void laLimiteParIpCouvreTousLesEmails() throws Exception {
        ProtectionConnexion p = new ProtectionConnexion();
        p.maxParEmail = 5;
        p.maxParIp = 20;
        p.fenetreS = 900;
        p.init();
        for (int i = 0; i < 20; i++) {
            p.essayer("connexion", "c" + i + "@exemple.tn", "10.0.0.1");
        }
        assertThrows(TropDEssaisException.class, () -> p.essayer("connexion", "autre@exemple.tn", "10.0.0.1"));
        // une autre adresse, ou un autre usage, n'est pas bloque
        p.essayer("connexion", "c1@exemple.tn", "10.0.0.2");
        p.essayer("oubli", "c1@exemple.tn", "10.0.0.1");
    }
}
