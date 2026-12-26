package enit.auth.service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.annotation.PreDestroy;
import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.quarkus.mailer.Mail;
import io.quarkus.mailer.Mailer;

/**
 * Envoie le code de reinitialisation en arriere-plan : la reponse HTTP est la meme, et prend le meme
 * temps, que l'email existe ou non.
 */
@ApplicationScoped
public class MotDePasseOublie {

    private static final Logger LOG = Logger.getLogger(MotDePasseOublie.class);

    @Inject
    AuthService service;
    @Inject
    Mailer mailer;
    @ConfigProperty(name = "auth.reinitialisation.duree-s")
    long duree;

    private final ExecutorService executeur = Executors.newFixedThreadPool(2);

    @PreDestroy
    void arreter() {
        executeur.shutdown();
    }

    public void demander(String email) {
        executeur.submit(() -> {
            try {
                String code = service.creerCodeReinitialisation(email);
                if (code != null) {
                    mailer.send(Mail.withText(AuthService.normaliser(email), "TripFlow : nouveau mot de passe",
                            "Bonjour,\n\nPour choisir un nouveau mot de passe, utilisez ce code dans les "
                                    + duree / 60 + " minutes :\n\n" + code + "\n\nSi vous n'avez rien demande, "
                                    + "ignorez ce message : votre mot de passe ne change pas.\n"));
                }
            } catch (RuntimeException e) {
                // ni l'email ni le code dans le journal
                LOG.error("envoi du code de reinitialisation impossible", e);
            }
        });
    }
}
