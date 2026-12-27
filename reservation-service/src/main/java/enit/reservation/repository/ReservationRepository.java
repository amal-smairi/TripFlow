package enit.reservation.repository;

import enit.reservation.domain.Etat;
import enit.reservation.domain.Reservation;
import java.util.List;
import java.util.UUID;
import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.transaction.Transactional;

@ApplicationScoped
@Transactional
public class ReservationRepository {

    @Inject
    EntityManager em;

    public List<Reservation> findAll() {
        return em.createQuery("from Reservation r order by r.creeLe", Reservation.class).getResultList();
    }

    public List<Reservation> findByClient(UUID clientId) {
        return em.createQuery("from Reservation r where r.clientId = :c order by r.creeLe", Reservation.class)
                .setParameter("c", clientId).getResultList();
    }

    public Reservation findById(UUID id) {
        return em.find(Reservation.class, id);
    }

    public Reservation findByCle(String cle) {
        return em.createQuery("from Reservation r where r.idempotenceCle = :c", Reservation.class)
                .setParameter("c", cle).getResultStream().findFirst().orElse(null);
    }

    public List<Reservation> findEnCours() {
        return em.createQuery("from Reservation r where r.etat not in :fin order by r.creeLe", Reservation.class)
                .setParameter("fin", List.of(Etat.CONFIRMEE, Etat.ANNULEE, Etat.A_VERIFIER))
                .getResultList();
    }

    public void insert(Reservation r) {
        em.persist(r);
    }

    public void update(Reservation r) {
        em.merge(r);
    }
}
