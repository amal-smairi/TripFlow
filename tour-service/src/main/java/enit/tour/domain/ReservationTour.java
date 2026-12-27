package enit.tour.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.Table;

/** Une reservation de tour = une saga. Cette table est le journal de la saga. */
@Entity
@Table(name = "ReservationsTour")
public class ReservationTour {

    @Id
    private UUID id;
    @Column(unique = true)
    private String cleIdempotence;

    /** id (auth-service) du client ; null pour une reservation anterieure a l'authentification */
    private UUID clientId;
    private UUID volId;
    private UUID chambreId;
    private UUID compteId;
    private BigDecimal montant;
    /** tracabilite avec paiement-service (reservationId cote paiement = id) */
    private UUID paiementId;
    private UUID remboursementId;
    /** vrai des que paiement-service a repondu REUSSI */
    private Boolean paiementConfirme = false;

    @Enumerated(EnumType.STRING)
    private StatutTour statut = StatutTour.EN_COURS;
    @Enumerated(EnumType.STRING)
    private EtatEtape etatVol = EtatEtape.NON_FAITE;
    @Enumerated(EnumType.STRING)
    private EtatEtape etatHotel = EtatEtape.NON_FAITE;
    @Enumerated(EnumType.STRING)
    private EtatEtape etatPaiement = EtatEtape.NON_FAITE;

    @Enumerated(EnumType.STRING)
    private CauseEchec causeEchec;
    private String motif;
    private Instant creeLe;

    public ReservationTour() {
    }

    public EtatEtape etat(Etape etape) {
        switch (etape) {
            case VOL:
                return etatVol;
            case HOTEL:
                return etatHotel;
            default:
                return etatPaiement;
        }
    }

    public void changerEtat(Etape etape, EtatEtape etat) {
        switch (etape) {
            case VOL:
                etatVol = etat;
                break;
            case HOTEL:
                etatHotel = etat;
                break;
            default:
                etatPaiement = etat;
        }
    }

    public boolean contient(EtatEtape etat) {
        return etatVol == etat || etatHotel == etat || etatPaiement == etat;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getCleIdempotence() {
        return cleIdempotence;
    }

    public void setCleIdempotence(String cleIdempotence) {
        this.cleIdempotence = cleIdempotence;
    }

    public UUID getClientId() {
        return clientId;
    }

    public void setClientId(UUID clientId) {
        this.clientId = clientId;
    }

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

    public UUID getPaiementId() {
        return paiementId;
    }

    public void setPaiementId(UUID paiementId) {
        this.paiementId = paiementId;
    }

    public UUID getRemboursementId() {
        return remboursementId;
    }

    public void setRemboursementId(UUID remboursementId) {
        this.remboursementId = remboursementId;
    }

    public boolean isPaiementConfirme() {
        return Boolean.TRUE.equals(paiementConfirme);
    }

    public void setPaiementConfirme(boolean paiementConfirme) {
        this.paiementConfirme = paiementConfirme;
    }

    /** false seulement si on sait qu'aucun REUSSI n'a ete recu (null : reservation anterieure a l'integration) */
    public boolean paiementJamaisConfirme() {
        return Boolean.FALSE.equals(paiementConfirme);
    }

    public StatutTour getStatut() {
        return statut;
    }

    public void setStatut(StatutTour statut) {
        this.statut = statut;
    }

    public EtatEtape getEtatVol() {
        return etatVol;
    }

    public void setEtatVol(EtatEtape etatVol) {
        this.etatVol = etatVol;
    }

    public EtatEtape getEtatHotel() {
        return etatHotel;
    }

    public void setEtatHotel(EtatEtape etatHotel) {
        this.etatHotel = etatHotel;
    }

    public EtatEtape getEtatPaiement() {
        return etatPaiement;
    }

    public void setEtatPaiement(EtatEtape etatPaiement) {
        this.etatPaiement = etatPaiement;
    }

    public CauseEchec getCauseEchec() {
        return causeEchec;
    }

    public void setCauseEchec(CauseEchec causeEchec) {
        this.causeEchec = causeEchec;
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public Instant getCreeLe() {
        return creeLe;
    }

    public void setCreeLe(Instant creeLe) {
        this.creeLe = creeLe;
    }
}