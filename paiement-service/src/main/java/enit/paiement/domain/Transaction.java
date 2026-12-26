package enit.paiement.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.Table;

/** Ligne d'historique : creee une fois, jamais modifiee ni supprimee. */
@Entity
@Table(name = "Transactions")
public class Transaction {

    @Id
    private UUID id;
    /** null pour une operation directe sur le compte (debiter, crediter, ajustement). */
    private UUID paiementId;
    @Column(nullable = false)
    private UUID compteId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeTransaction type;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal montant;
    @Column(nullable = false)
    private Instant dateTransaction;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutTransaction statut;
    private String description;
    /** false pour CARTE et VIREMENT, et pour les operations refusees. */
    private boolean impacteSolde;

    public Transaction() {
    }

    public Transaction(UUID paiementId, UUID compteId, TypeTransaction type, BigDecimal montant,
            StatutTransaction statut, boolean impacteSolde, String description) {
        this.id = UUID.randomUUID();
        this.paiementId = paiementId;
        this.compteId = compteId;
        this.type = type;
        this.montant = montant;
        this.statut = statut;
        this.impacteSolde = impacteSolde;
        this.description = description;
        this.dateTransaction = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getPaiementId() {
        return paiementId;
    }

    public UUID getCompteId() {
        return compteId;
    }

    public TypeTransaction getType() {
        return type;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public Instant getDateTransaction() {
        return dateTransaction;
    }

    public StatutTransaction getStatut() {
        return statut;
    }

    public String getDescription() {
        return description;
    }

    public boolean isImpacteSolde() {
        return impacteSolde;
    }
}
