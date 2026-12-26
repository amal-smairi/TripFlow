package enit.paiement.domain;

import java.time.Instant;
import java.util.UUID;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/** Reservation annulee : plus aucun paiement n'est accepte pour elle, meme s'il arrive en retard. */
@Entity
@Table(name = "ReservationsAnnulees")
public class ReservationAnnulee {

    @Id
    private UUID reservationId;
    private Instant annuleeLe;

    public ReservationAnnulee() {
    }

    public ReservationAnnulee(UUID reservationId) {
        this.reservationId = reservationId;
        this.annuleeLe = Instant.now();
    }
}
