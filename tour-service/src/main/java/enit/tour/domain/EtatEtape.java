package enit.tour.domain;

public enum EtatEtape {
    /** jamais executee (ou service injoignable : on est sur que rien n'a ete fait) */
    NON_FAITE,
    /** appel en cours : note AVANT l'appel, pour savoir ou on en etait apres un crash */
    EN_COURS,
    FAITE,
    /** refusee par le service (plus de place, solde insuffisant, id inconnu) */
    REFUSEE,
    /** annulation en cours : notee AVANT l'appel */
    ANNULATION_EN_COURS,
    ANNULEE,
    /** paiement seulement : annulation pas encore obtenue, a rejouer (elle est idempotente) */
    A_ANNULER,
    /** appel parti mais sans reponse exploitable : on ne sait pas s'il a ete execute */
    INCERTAINE
}
