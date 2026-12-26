package enit.tour.domain;

public enum StatutTour {
    EN_COURS,
    /** etat final : vol + hotel reserves et compte debite */
    CONFIRMEE,
    /** une etape a echoue, il reste des etapes a annuler */
    EN_COMPENSATION,
    /** etat final : tout ce qui avait ete fait a ete annule */
    ANNULEE,
    /** etat final automatique : une etape est INCERTAINE, verification humaine necessaire */
    A_VERIFIER
}
