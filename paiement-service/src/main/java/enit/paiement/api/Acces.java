package enit.paiement.api;

import java.util.UUID;

import javax.enterprise.context.RequestScoped;
import javax.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;

import enit.paiement.domain.Compte;
import enit.paiement.exceptions.AccesRefuseException;
import enit.paiement.repository.CompteRepository;
import io.quarkus.security.identity.SecurityIdentity;

/** Un ADMIN consulte tout, un CLIENT seulement ce qui concerne ses propres comptes. */
@RequestScoped
public class Acces {

    @Inject
    SecurityIdentity identite;
    @Inject
    JsonWebToken jwt;
    @Inject
    CompteRepository comptes;

    public boolean estAdmin() {
        return identite.hasRole("ADMIN");
    }

    public UUID clientId() {
        return UUID.fromString(jwt.getSubject());
    }

    public void verifier(Compte c) throws AccesRefuseException {
        if (!estAdmin() && (c == null || !clientId().equals(c.getProprietaireId()))) {
            throw new AccesRefuseException("ce compte n'appartient pas au client");
        }
    }

    public void verifierCompte(UUID compteId) throws AccesRefuseException {
        if (!estAdmin()) {
            verifier(compteId == null ? null : comptes.find(compteId));
        }
    }
}
