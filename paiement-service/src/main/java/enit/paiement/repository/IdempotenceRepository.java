package enit.paiement.repository;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceException;

import enit.paiement.domain.RequeteIdempotente;
import enit.paiement.exceptions.ConflitException;

@ApplicationScoped
public class IdempotenceRepository {

    @Inject
    EntityManager em;

    public RequeteIdempotente find(String cle) {
        return em.find(RequeteIdempotente.class, cle);
    }

    public void persist(RequeteIdempotente r) throws ConflitException {
        try {
            em.persist(r);
            em.flush();
        } catch (PersistenceException e) {
            // la transaction est annulee : rien n'a ete debite ni credite
            throw new ConflitException("Idempotency-Key deja utilisee par une requete simultanee");
        }
    }
}
