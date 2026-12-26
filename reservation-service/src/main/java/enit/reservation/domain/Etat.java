package enit.reservation.domain;

/** Etats d'une reservation de tour (machine a etats de la saga). */
public enum Etat {
    EN_ATTENTE, VOL_RESERVE, HOTEL_RESERVE, CONFIRMEE,
    COMPENSATION, ANNULEE, A_VERIFIER;

    public boolean terminal() {
        return this == CONFIRMEE || this == ANNULEE || this == A_VERIFIER;
    }
}
