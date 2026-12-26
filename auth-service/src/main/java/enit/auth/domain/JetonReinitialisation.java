package enit.auth.domain;

import java.time.Instant;
import java.util.UUID;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/** Code envoye par email pour choisir un nouveau mot de passe. Un seul est valable par utilisateur. */
@Entity
@Table(name = "JetonsReinitialisation")
public class JetonReinitialisation {

    @Id
    private UUID utilisateurId;
    /** empreinte SHA-256 : le code lui-meme n'est jamais enregistre */
    @Column(unique = true, nullable = false, length = 64)
    private String empreinte;
    @Column(nullable = false)
    private Instant expireLe;

    public JetonReinitialisation() {
    }

    public JetonReinitialisation(UUID utilisateurId, String empreinte, Instant expireLe) {
        this.utilisateurId = utilisateurId;
        this.empreinte = empreinte;
        this.expireLe = expireLe;
    }

    public UUID getUtilisateurId() {
        return utilisateurId;
    }

    public String getEmpreinte() {
        return empreinte;
    }

    public Instant getExpireLe() {
        return expireLe;
    }
}
