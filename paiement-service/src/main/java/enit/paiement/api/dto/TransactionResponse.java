package enit.paiement.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import enit.paiement.domain.StatutTransaction;
import enit.paiement.domain.Transaction;
import enit.paiement.domain.TypeTransaction;

public class TransactionResponse {
    public UUID id;
    public UUID paiementId;
    public UUID compteId;
    public TypeTransaction type;
    public BigDecimal montant;
    public Instant dateTransaction;
    public StatutTransaction statut;
    public String description;
    public boolean impacteSolde;

    public static TransactionResponse de(Transaction t) {
        TransactionResponse r = new TransactionResponse();
        r.id = t.getId();
        r.paiementId = t.getPaiementId();
        r.compteId = t.getCompteId();
        r.type = t.getType();
        r.montant = t.getMontant();
        r.dateTransaction = t.getDateTransaction();
        r.statut = t.getStatut();
        r.description = t.getDescription();
        r.impacteSolde = t.isImpacteSolde();
        return r;
    }
}
