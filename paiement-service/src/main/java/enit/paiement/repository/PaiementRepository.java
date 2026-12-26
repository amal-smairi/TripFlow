package enit.paiement.repository;

import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import javax.persistence.PersistenceException;

import enit.paiement.domain.Paiement;
import enit.paiement.exceptions.ConflitException;

@ApplicationScoped
public class PaiementRepository {

    @Inject
    EntityManager em;

    public Paiement find(UUID id) {
        return em.find(Paiement.class, id);
    }

    public Paiement verrouiller(UUID id) {
        return em.find(Paiement.class, id, LockModeType.PESSIMISTIC_WRITE);
    }

    /** Lit le compte d'un paiement sans charger l'entite (pour verrouiller le compte d'abord). */
    public UUID compteDe(UUID paiementId) {
        List<UUID> l = em.createQuery("select p.compteId from Paiement p where p.id = :id", UUID.class)
                .setParameter("id", paiementId).getResultList();
        return l.isEmpty() ? null : l.get(0);
    }

    public List<Paiement> findAll() {
        return em.createQuery("select p from Paiement p order by p.datePaiement", Paiement.class).getResultList();
    }

    public List<Paiement> findByCompte(UUID compteId) {
        return em.createQuery("select p from Paiement p where p.compteId = :c order by p.datePaiement", Paiement.class)
                .setParameter("c", compteId).getResultList();
    }

    public List<Paiement> findByReservation(UUID reservationId) {
        return em.createQuery("select p from Paiement p where p.reservationId = :r order by p.datePaiement", Paiement.class)
                .setParameter("r", reservationId).getResultList();
    }

    public boolean reservationActive(UUID reservationId) {
        return !em.createQuery("select p.id from Paiement p where p.reservationActive = :r", UUID.class)
                .setParameter("r", reservationId).getResultList().isEmpty();
    }

    /** flush immediat : deux paiements simultanes d'une reservation donnent un 409 et non un 500. */
    public void persist(Paiement p) throws ConflitException {
        try {
            em.persist(p);
            em.flush();
        } catch (PersistenceException e) {
            throw new ConflitException("un paiement existe deja pour cette reservation");
        }
    }
}
