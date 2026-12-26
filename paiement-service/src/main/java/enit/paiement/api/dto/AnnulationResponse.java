package enit.paiement.api.dto;

import java.util.UUID;
import enit.paiement.domain.StatutPaiement;

/** paiementId null : aucun paiement n'existait pour cette reservation. */
public class AnnulationResponse {
    public UUID reservationId;
    public UUID paiementId;
    public UUID remboursementId;
    public StatutPaiement statut;
}
