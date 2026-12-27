package enit.tour.repository;

import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.transaction.Transactional;

import enit.tour.domain.ReservationTour;
import enit.tour.domain.StatutTour;

/** Chaque ecriture est une petite transaction locale : l'etat est valide avant l'appel suivant. */
@ApplicationScoped
public class ReservationTourRepository {

    @Inject
    EntityManager em;

    @Transactional
    public List<ReservationTour> findAll() {
        return em.createQuery("from ReservationTour order by creeLe desc", ReservationTour.class)
                .getResultList();
    }

    @Transactional
    public List<ReservationTour> findByClient(UUID clientId) {
        return em.createQuery("from ReservationTour where clientId = :c order by creeLe desc", ReservationTour.class)
                .setParameter("c", clientId).getResultList();
    }

    @Transactional
    public ReservationTour findById(UUID id) {
        return em.find(ReservationTour.class, id);
    }

    @Transactional
    public ReservationTour findByCle(String cle) {
        return em.createQuery("from ReservationTour where cleIdempotence = :c", ReservationTour.class)
                .setParameter("c", cle).getResultList().stream().findFirst().orElse(null);
    }

    @Transactional
    public List<ReservationTour> findNonTerminees() {
        return em.createQuery("from ReservationTour where statut = :a or statut = :b", ReservationTour.class)
                .setParameter("a", StatutTour.EN_COURS)
                .setParameter("b", StatutTour.EN_COMPENSATION)
                .getResultList();
    }

    @Transactional
    public void insert(ReservationTour r) {
        em.persist(r);
    }

    @Transactional
    public void save(ReservationTour r) {
        em.merge(r);
    }
}
