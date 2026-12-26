package enit.paiement.api.dto;

import java.math.BigDecimal;

/** montant absent : remboursement total du reste. */
public class RemboursementRequest {
    public BigDecimal montant;
    public String motif;
}
