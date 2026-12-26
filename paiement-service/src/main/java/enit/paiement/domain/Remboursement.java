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

@Entity
@Table(name = "Remboursements")
public class Remboursement {

    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID paiementId;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal montant;
    @Column(nullable = false)
    private Instant dateRemboursement;
    private String motif;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutRemboursement statut;

    public Remboursement() {
    }

    public Remboursement(UUID paiementId, BigDecimal montant, String motif, StatutRemboursement statut) {
        this.id = UUID.randomUUID();
        this.paiementId = paiementId;
        this.montant = montant;
        this.motif = motif;
        this.statut = statut;
        this.dateRemboursement = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getPaiementId() {
        return paiementId;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public Instant getDateRemboursement() {
        return dateRemboursement;
    }

    public String getMotif() {
        return motif;
    }

    public StatutRemboursement getStatut() {
        return statut;
    }
}
