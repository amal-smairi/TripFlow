package enit.auth.service;

import java.time.Clock;
import java.time.Duration;

import javax.annotation.PostConstruct;
import javax.enterprise.context.ApplicationScoped;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import enit.auth.exceptions.TropDEssaisException;

/**
 * Deux limites : par email ET adresse IP (un attaquant ne peut donc pas bloquer le compte d'un client
 * qui se connecte d'ailleurs), et par adresse IP (essai d'un mot de passe sur beaucoup d'emails).
 */
@ApplicationScoped
public class ProtectionConnexion {

    @ConfigProperty(name = "auth.essais.max-par-email")
    int maxParEmail;
    @ConfigProperty(name = "auth.essais.max-par-ip")
    int maxParIp;
    @ConfigProperty(name = "auth.essais.fenetre-s")
    long fenetreS;

    private Limiteur parEmail;
    private Limiteur parIp;

    @PostConstruct
    void init() {
        Duration fenetre = Duration.ofSeconds(fenetreS);
        parEmail = new Limiteur(maxParEmail, fenetre, Clock.systemUTC());
        parIp = new Limiteur(maxParIp, fenetre, Clock.systemUTC());
    }

    /** usage separe les compteurs de la connexion et du mot de passe oublie. */
    public void essayer(String usage, String email, String ip) throws TropDEssaisException {
        // l'IP d'abord : une IP bloquee n'ajoute plus de compteurs par email
        parIp.essayer(usage + "|" + ip);
        parEmail.essayer(cle(usage, email, ip));
    }

    public void reussi(String usage, String email, String ip) {
        parIp.rendre(usage + "|" + ip);
        parEmail.oublier(cle(usage, email, ip));
    }

    private static String cle(String usage, String email, String ip) {
        // empreinte : taille fixe, quel que soit le texte recu
        return usage + "|" + ip + "|" + Secrets.empreinte(AuthService.normaliser(email));
    }
}
