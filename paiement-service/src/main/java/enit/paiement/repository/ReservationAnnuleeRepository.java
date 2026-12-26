package enit.paiement.repository;

import java.util.UUID;
import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import enit.paiement.domain.ReservationAnnulee;

@ApplicationScoped
public class ReservationAnnuleeRepository {

    @Inject
    EntityManager em;

    public boolean existe(UUID reservationId) {
        return em.find(ReservationAnnulee.class, reservationId) != null;
    }

    public void marquer(UUID reservationId) {
        if (!existe(reservationId)) {
            em.persist(new ReservationAnnulee(reservationId));
        }
    }
}
