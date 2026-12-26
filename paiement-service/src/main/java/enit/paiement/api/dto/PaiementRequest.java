package enit.paiement.api.dto;

import java.math.BigDecimal;
import java.util.UUID;

import enit.paiement.domain.MethodePaiement;

public class PaiementRequest {
    public UUID compteId;
    public UUID reservationId;
    public BigDecimal montant;
    public MethodePaiement methodePaiement;
    public String description;
}
