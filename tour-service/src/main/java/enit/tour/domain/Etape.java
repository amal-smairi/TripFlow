package enit.tour.domain;

/** Les etapes de la saga, dans l'ordre d'execution. La compensation suit l'ordre inverse. */
public enum Etape {
    VOL, HOTEL, PAIEMENT
}
