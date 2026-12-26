package enit.auth.domain;

import java.time.Instant;
import java.util.UUID;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/** Jeton a usage unique. Tous les jetons issus d'une meme connexion partagent la meme session. */
@Entity
@Table(name = "JetonsRafraichissement")
public class JetonRafraichissement {

    /** empreinte SHA-256 : le jeton lui-meme n'est jamais enregistre */
    @Id
    @Column(length = 64)
    private String empreinte;
    @Column(nullable = false)
    private UUID utilisateurId;
    @Column(nullable = false)
    private UUID sessionId;
    @Column(nullable = false)
    private Instant expireLe;
    private boolean utilise;
    private boolean revoque;

    public JetonRafraichissement() {
    }

    public JetonRafraichissement(String empreinte, UUID utilisateurId, UUID sessionId, Instant expireLe) {
        this.empreinte = empreinte;
        this.utilisateurId = utilisateurId;
        this.sessionId = sessionId;
        this.expireLe = expireLe;
    }

    public UUID getUtilisateurId() {
        return utilisateurId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public Instant getExpireLe() {
        return expireLe;
    }

    public boolean isUtilise() {
        return utilise;
    }

    public void setUtilise(boolean utilise) {
        this.utilise = utilise;
    }

    public boolean isRevoque() {
        return revoque;
    }
}
