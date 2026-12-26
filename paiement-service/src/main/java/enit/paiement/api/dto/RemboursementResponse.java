package enit.paiement.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import enit.paiement.domain.Remboursement;
import enit.paiement.domain.StatutRemboursement;

public class RemboursementResponse {
    public UUID id;
    public UUID paiementId;
    public BigDecimal montant;
    public Instant dateRemboursement;
    public String motif;
    public StatutRemboursement statut;

    public static RemboursementResponse de(Remboursement x) {
        RemboursementResponse r = new RemboursementResponse();
        r.id = x.getId();
        r.paiementId = x.getPaiementId();
        r.montant = x.getMontant();
        r.dateRemboursement = x.getDateRemboursement();
        r.motif = x.getMotif();
        r.statut = x.getStatut();
        return r;
    }
}
