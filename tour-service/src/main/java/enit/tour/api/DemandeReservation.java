package enit.tour.api;

import java.math.BigDecimal;
import java.util.UUID;

/** Corps de POST /api/v1/tours. */
public class DemandeReservation {

    private UUID volId;
    private UUID chambreId;
    private UUID compteId;
    private BigDecimal montant;

    public UUID getVolId() {
        return volId;
    }

    public void setVolId(UUID volId) {
        this.volId = volId;
    }

    public UUID getChambreId() {
        return chambreId;
    }

    public void setChambreId(UUID chambreId) {
        this.chambreId = chambreId;
    }

    public UUID getCompteId() {
        return compteId;
    }

    public void setCompteId(UUID compteId) {
        this.compteId = compteId;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public void setMontant(BigDecimal montant) {
        this.montant = montant;
    }
}
