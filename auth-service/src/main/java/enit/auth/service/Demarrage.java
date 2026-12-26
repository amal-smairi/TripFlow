package enit.auth.service;

import java.util.Optional;

import javax.enterprise.context.ApplicationScoped;
import javax.enterprise.event.Observes;
import javax.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.quarkus.runtime.StartupEvent;

/** Prepare la cle, les secrets des services et le premier administrateur. */
@ApplicationScoped
public class Demarrage {

    @Inject
    Secrets secrets;
    @Inject
    AuthService service;
    @ConfigProperty(name = "auth.admin.email")
    String email;
    @ConfigProperty(name = "auth.admin.mot-de-passe")
    Optional<String> motDePasse;

    void demarrer(@Observes StartupEvent e) throws Exception {
        secrets.getCleId();
        service.creerAdminSiAbsent(email, motDePasse.orElseGet(secrets::motDePasseAdmin));
    }
}
