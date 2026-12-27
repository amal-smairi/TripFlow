package enit.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import enit.auth.exceptions.TropDEssaisException;

/**
 * Compte les essais par cle, sur une fenetre de temps qui commence au premier essai. Les compteurs sont
 * en memoire : ils repartent de zero au redemarrage et ne sont pas partages entre plusieurs instances.
 */
public class Limiteur {

    private static class Compteur {
        int essais;
        Instant fin;
    }

    private final int maximum;
    private final Duration fenetre;
    private final Clock horloge;
    private final Map<String, Compteur> compteurs = new HashMap<>();

    public Limiteur(int maximum, Duration fenetre, Clock horloge) {
        this.maximum = maximum;
        this.fenetre = fenetre;
        this.horloge = horloge;
    }

    /** Compte l'essai AVANT la verification : des essais simultanes ne peuvent pas depasser le maximum. */
    public synchronized void essayer(String cle) throws TropDEssaisException {
        Instant maintenant = horloge.instant();
        compteurs.values().removeIf(c -> !maintenant.isBefore(c.fin));
        Compteur c = compteurs.computeIfAbsent(cle, x -> {
            Compteur nouveau = new Compteur();
            nouveau.fin = maintenant.plus(fenetre);
            return nouveau;
        });
        if (c.essais >= maximum) {
            throw new TropDEssaisException(Math.max(1, Duration.between(maintenant, c.fin).getSeconds()));
        }
        c.essais++;
    }

    /** L'essai etait bon : il ne compte pas. */
    public synchronized void rendre(String cle) {
        Compteur c = compteurs.get(cle);
        if (c != null && --c.essais <= 0) {
            compteurs.remove(cle);
        }
    }

    public synchronized void oublier(String cle) {
        compteurs.remove(cle);
    }

    synchronized int taille() {
        return compteurs.size();
    }
}
