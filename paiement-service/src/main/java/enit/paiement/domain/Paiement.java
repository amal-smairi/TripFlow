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
@Table(name = "Paiements")
public class Paiement {

    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID compteId;
    @Column(nullable = false)
    private UUID reservationId;
    /**
     * Vaut reservationId tant que le paiement est actif (EN_ATTENTE ou REUSSI), null sinon.
     * La contrainte unique interdit deux paiements actifs pour la meme reservation,
     * meme si deux requetes arrivent en meme temps.
     */
    @Column(unique = true)
    private UUID reservationActive;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal montant;
    @Column(nullable = false)
    private Instant datePaiement;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutPaiement statut;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MethodePaiement methodePaiement;
    private String description;

    public Paiement() {
    }

    public Paiement(UUID compteId, UUID reservationId, BigDecimal montant, MethodePaiement methode,
            String description) {
        this.id = UUID.randomUUID();
        this.compteId = compteId;
        this.reservationId = reservationId;
        this.montant = montant;
        this.methodePaiement = methode;
        this.description = description;
        this.datePaiement = Instant.now();
    }

    /** Seul moyen de changer le statut : garde reservationActive coherente. */
    public void changerStatut(StatutPaiement nouveau) {
        this.statut = nouveau;
        boolean actif = nouveau == StatutPaiement.EN_ATTENTE || nouveau == StatutPaiement.REUSSI;
        this.reservationActive = actif ? reservationId : null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompteId() {
        return compteId;
    }

    public UUID getReservationId() {
        return reservationId;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public Instant getDatePaiement() {
        return datePaiement;
    }

    public StatutPaiement getStatut() {
        return statut;
    }

    public MethodePaiement getMethodePaiement() {
        return methodePaiement;
    }

    public String getDescription() {
        return description;
    }
}
