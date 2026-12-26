package enit.auth.service;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.PersistenceException;
import javax.transaction.Transactional;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import enit.auth.api.dto.JetonsResponse;
import enit.auth.domain.JetonRafraichissement;
import enit.auth.domain.JetonReinitialisation;
import enit.auth.domain.Role;
import enit.auth.domain.Utilisateur;
import enit.auth.exceptions.AuthentificationException;
import enit.auth.exceptions.ConflitException;
import enit.auth.exceptions.InvalidOperationException;
import enit.auth.repository.JetonRepository;
import enit.auth.repository.UtilisateurRepository;
import io.smallrye.jwt.build.Jwt;

@ApplicationScoped
public class AuthService {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    /** verifiee quand l'email est inconnu, pour que la duree de la reponse ne le revele pas */
    private static final String EMPREINTE_FACTICE = MotsDePasse.hacher(Secrets.aleatoire());

    @Inject
    UtilisateurRepository utilisateurs;
    @Inject
    JetonRepository jetons;
    @Inject
    Secrets secrets;
    @ConfigProperty(name = "mp.jwt.verify.issuer")
    String emetteur;
    @ConfigProperty(name = "mp.jwt.verify.audiences")
    String audience;
    @ConfigProperty(name = "auth.acces.duree-s")
    long dureeAcces;
    @ConfigProperty(name = "auth.rafraichissement.duree-s")
    long dureeRafraichissement;
    @ConfigProperty(name = "auth.reinitialisation.duree-s")
    long dureeReinitialisation;

    /** L'inscription publique cree toujours un CLIENT. */
    @Transactional(rollbackOn = Exception.class)
    public Utilisateur inscrire(String email, String motDePasse)
            throws InvalidOperationException, ConflitException {
        return creer(email, motDePasse, Role.CLIENT);
    }

    @Transactional(rollbackOn = Exception.class)
    public void creerAdminSiAbsent(String email, String motDePasse)
            throws InvalidOperationException, ConflitException {
        if (!utilisateurs.existe(Role.ADMIN)) {
            creer(email, motDePasse, Role.ADMIN);
        }
    }

    private Utilisateur creer(String email, String motDePasse, Role role)
            throws InvalidOperationException, ConflitException {
        String e = normaliser(email);
        if (e.length() > 254 || !EMAIL.matcher(e).matches()) {
            throw new InvalidOperationException("email invalide");
        }
        MotsDePasse.valider(motDePasse);
        if (utilisateurs.findByEmail(e) != null) {
            throw new ConflitException("cet email est deja utilise");
        }
        Utilisateur u = new Utilisateur(e, MotsDePasse.hacher(motDePasse), role);
        try {
            utilisateurs.persist(u);
        } catch (PersistenceException ex) {
            // deux inscriptions simultanees : la contrainte unique bloque la 2e
            throw new ConflitException("cet email est deja utilise");
        }
        return u;
    }

    @Transactional(rollbackOn = Exception.class)
    public JetonsResponse connecter(String email, String motDePasse) throws AuthentificationException {
        Utilisateur u = utilisateurs.findByEmail(normaliser(email));
        boolean ok = MotsDePasse.correspond(motDePasse == null ? "" : motDePasse,
                u == null ? EMPREINTE_FACTICE : u.getMotDePasse());
        if (u == null || !ok) {
            throw new AuthentificationException("email ou mot de passe incorrect");
        }
        // le mot de passe a pu changer pendant la verification
        String verifiee = u.getMotDePasse();
        u = utilisateurs.verrouiller(u.getId());
        if (!u.getMotDePasse().equals(verifiee)) {
            throw new AuthentificationException("email ou mot de passe incorrect");
        }
        jetons.supprimerExpires();
        return emettre(u, UUID.randomUUID());
    }

    /**
     * Echange un jeton contre deux nouveaux. Un jeton deja utilise a peut-etre ete vole : toute la
     * session est alors fermee. Cette fermeture doit etre validee malgre l'exception (dontRollbackOn).
     */
    @Transactional(rollbackOn = Exception.class, dontRollbackOn = AuthentificationException.class)
    public JetonsResponse rafraichir(String jeton) throws AuthentificationException {
        JetonRafraichissement j = trouver(jeton);
        if (j == null || j.isRevoque() || j.getExpireLe().isBefore(Instant.now())) {
            throw new AuthentificationException("session expiree ou invalide");
        }
        if (j.isUtilise()) {
            jetons.revoquerSession(j.getSessionId());
            throw new AuthentificationException("session expiree ou invalide");
        }
        Utilisateur u = utilisateurs.find(j.getUtilisateurId());
        if (u == null) {
            throw new AuthentificationException("session expiree ou invalide");
        }
        j.setUtilise(true);
        return emettre(u, j.getSessionId());
    }

    /** Sans effet si le jeton est inconnu : se deconnecter deux fois n'est pas une erreur. */
    @Transactional(rollbackOn = Exception.class)
    public void deconnecter(String jeton) {
        JetonRafraichissement j = trouver(jeton);
        if (j != null) {
            jetons.revoquerSession(j.getSessionId());
        }
    }

    /** Renvoie le code a envoyer par email, ou null si l'email est inconnu. */
    @Transactional(rollbackOn = Exception.class)
    public String creerCodeReinitialisation(String email) {
        Utilisateur u = utilisateurs.findByEmail(normaliser(email));
        if (u == null) {
            return null;
        }
        utilisateurs.verrouiller(u.getId());
        String code = Secrets.aleatoire();
        jetons.enregistrer(new JetonReinitialisation(u.getId(), Secrets.empreinte(code),
                Instant.now().plusSeconds(dureeReinitialisation)));
        return code;
    }

    /** Change le mot de passe et ferme toutes les sessions : l'ancien mot de passe etait peut-etre connu. */
    @Transactional(rollbackOn = Exception.class)
    public void reinitialiser(String code, String motDePasse) throws InvalidOperationException {
        // avant le code : un mot de passe trop court ne doit pas le consommer
        MotsDePasse.valider(motDePasse);
        JetonReinitialisation j = code == null ? null : jetons.findReinitialisation(Secrets.empreinte(code));
        Utilisateur u = j == null ? null : utilisateurs.verrouiller(j.getUtilisateurId());
        if (u == null || j.getExpireLe().isBefore(Instant.now()) || !jetons.consommer(j)) {
            throw new InvalidOperationException("code invalide ou expire");
        }
        u.setMotDePasse(MotsDePasse.hacher(motDePasse));
        jetons.revoquerUtilisateur(u.getId());
    }

    public JetonsResponse jetonService(String service, String secret) throws AuthentificationException {
        if (!secrets.serviceReconnu(service, secret)) {
            throw new AuthentificationException("service ou secret incorrect");
        }
        JetonsResponse r = new JetonsResponse();
        r.accessToken = signer(service, service, Role.SERVICE);
        r.expiresIn = dureeAcces;
        return r;
    }

    private JetonRafraichissement trouver(String jeton) {
        JetonRafraichissement j = jeton == null ? null : jetons.find(Secrets.empreinte(jeton));
        if (j != null) {
            // deux utilisations simultanees du meme jeton sont traitees l'une apres l'autre
            utilisateurs.verrouiller(j.getUtilisateurId());
            jetons.relire(j);
        }
        return j;
    }

    private JetonsResponse emettre(Utilisateur u, UUID session) {
        String jeton = Secrets.aleatoire();
        jetons.persist(new JetonRafraichissement(Secrets.empreinte(jeton), u.getId(), session,
                Instant.now().plusSeconds(dureeRafraichissement)));
        JetonsResponse r = new JetonsResponse();
        r.accessToken = signer(u.getId().toString(), u.getEmail(), u.getRole());
        r.refreshToken = jeton;
        r.expiresIn = dureeAcces;
        return r;
    }

    private String signer(String sujet, String nom, Role role) {
        return Jwt.issuer(emetteur).audience(audience).subject(sujet).upn(nom).groups(role.name())
                .expiresIn(dureeAcces).jws().keyId(secrets.getCleId()).sign(secrets.getClePrivee());
    }

    static String normaliser(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
