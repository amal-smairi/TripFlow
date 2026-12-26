package enit.reservation.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import javax.persistence.*;

/** Reservation de tour : donnees metier + journal d'avancement de la saga. */
@Entity
@Table(name = "Reservations")
public class Reservation {

    @Id
    private UUID id;
    /** id (auth-service) du client ; null pour une reservation anterieure a l'authentification */
    private UUID clientId;
    private UUID compteId;
    private UUID chambreId;
    private UUID volId;
    private BigDecimal montant;
    @Column(unique = true)
    private String idempotenceCle;
    @Enumerated(EnumType.STRING)
    private Etat etat = Etat.EN_ATTENTE;
    private String enCours;
    private boolean volPris;
    private boolean chambrePrise;
    private boolean aVerifier;
    private int tentatives;
    @Column(length = 500)
    private String motif;
    private Instant creeLe = Instant.now();

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getClientId() {
        return clientId;
    }

    public void setClientId(UUID clientId) {
        this.clientId = clientId;
    }

    public UUID getCompteId() {
        return compteId;
    }

    public void setCompteId(UUID compteId) {
        this.compteId = compteId;
    }

    public UUID getChambreId() {
        return chambreId;
    }

    public void setChambreId(UUID chambreId) {
        this.chambreId = chambreId;
    }

    public UUID getVolId() {
        return volId;
    }

    public void setVolId(UUID volId) {
        this.volId = volId;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public void setMontant(BigDecimal montant) {
        this.montant = montant;
    }

    public String getIdempotenceCle() {
        return idempotenceCle;
    }

    public void setIdempotenceCle(String idempotenceCle) {
        this.idempotenceCle = idempotenceCle;
    }

    public Etat getEtat() {
        return etat;
    }

    public void setEtat(Etat etat) {
        this.etat = etat;
    }

    public String getEnCours() {
        return enCours;
    }

    public void setEnCours(String enCours) {
        this.enCours = enCours;
    }

    public boolean isVolPris() {
        return volPris;
    }

    public void setVolPris(boolean volPris) {
        this.volPris = volPris;
    }

    public boolean isChambrePrise() {
        return chambrePrise;
    }

    public void setChambrePrise(boolean chambrePrise) {
        this.chambrePrise = chambrePrise;
    }

    public boolean isAVerifier() {
        return aVerifier;
    }

    public void setAVerifier(boolean aVerifier) {
        this.aVerifier = aVerifier;
    }

    public int getTentatives() {
        return tentatives;
    }

    public void setTentatives(int tentatives) {
        this.tentatives = tentatives;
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
