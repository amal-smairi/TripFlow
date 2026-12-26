package enit.paiement.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import enit.paiement.domain.MethodePaiement;
import enit.paiement.domain.Paiement;
import enit.paiement.domain.StatutPaiement;

public class PaiementResponse {
    public UUID id;
    public UUID compteId;
    public UUID reservationId;
    public BigDecimal montant;
    public Instant datePaiement;
    public StatutPaiement statut;
    public MethodePaiement methodePaiement;
    public String description;

    public static PaiementResponse de(Paiement p) {
        PaiementResponse r = new PaiementResponse();
        r.id = p.getId();
        r.compteId = p.getCompteId();
        r.reservationId = p.getReservationId();
        r.montant = p.getMontant();
        r.datePaiement = p.getDatePaiement();
        r.statut = p.getStatut();
        r.methodePaiement = p.getMethodePaiement();
        r.description = p.getDescription();
        return r;
    }
}
