package enit.reservation.saga;

import enit.reservation.domain.Reservation;

/** Persiste l'avancement (une transaction locale par appel). */
public interface Journal {
    void enregistrer(Reservation reservation);
}
