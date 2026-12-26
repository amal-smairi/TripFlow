package enit.paiement.service;

import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;

import enit.paiement.domain.RequeteIdempotente;
import enit.paiement.exceptions.ConflitException;
import enit.paiement.exceptions.InvalidOperationException;
import enit.paiement.repository.IdempotenceRepository;

/**
 * A utiliser dans une transaction, apres avoir verrouille le compte : la 2e requete portant
 * la meme cle attend la fin de la 1re, puis la trouve enregistree.
 */
@ApplicationScoped
public class IdempotenceService {

    @Inject
    IdempotenceRepository repo;

    public void obligatoire(String cle) throws InvalidOperationException {
        if (cle == null) {
            throw new InvalidOperationException("l'en-tete Idempotency-Key est obligatoire");
        }
    }

    /** La requete deja executee avec cette cle, ou null. */
    public RequeteIdempotente dejaExecutee(String cle, String empreinte)
            throws ConflitException, InvalidOperationException {
        if (cle == null) {
            return null;
        }
        if (cle.trim().isEmpty() || cle.length() > 100) {
            throw new InvalidOperationException("Idempotency-Key invalide (1 a 100 caracteres)");
        }
        RequeteIdempotente r = repo.find(cle);
        if (r != null && !r.getEmpreinte().equals(empreinte)) {
            throw new ConflitException("cette Idempotency-Key a deja servi pour une autre demande");
        }
        return r;
    }

    public void memoriser(String cle, String empreinte, UUID ressourceId) throws ConflitException {
        if (cle != null) {
            repo.persist(new RequeteIdempotente(cle, empreinte, ressourceId));
        }
    }
}
