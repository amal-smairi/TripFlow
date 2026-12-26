package enit.reservation.saga;

import enit.reservation.domain.Reservation;

public interface Partenaires {
    Resultat appeler(Operation operation, Reservation reservation);
}
