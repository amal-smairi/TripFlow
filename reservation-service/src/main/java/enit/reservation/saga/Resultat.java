package enit.reservation.saga;

/** Issue d'un appel a un service partenaire. */
public enum Resultat {
    /** 2xx : l'operation a ete faite. */
    OK,
    /** 4xx : refus metier, rien n'a ete modifie. */
    REFUS,
    /** Connexion impossible ou jeton refuse : rien n'a ete execute, on peut reessayer. */
    INJOIGNABLE,
    /** Timeout, coupure ou 5xx : on ignore si l'operation a eu lieu. */
    INCONNU
}
