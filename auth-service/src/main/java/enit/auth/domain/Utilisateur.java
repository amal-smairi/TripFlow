package enit.auth.domain;

import java.time.Instant;
import java.util.UUID;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.Table;

/** Jamais renvoye tel quel par l'API : il contient l'empreinte du mot de passe. */
@Entity
@Table(name = "Utilisateurs")
public class Utilisateur {

    @Id
    private UUID id;
    @Column(unique = true, nullable = false)
    private String email;
    /** empreinte bcrypt */
    @Column(nullable = false)
    private String motDePasse;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;
    private Instant creeLe;

    public Utilisateur() {
    }

    public Utilisateur(String email, String motDePasse, Role role) {
        this.id = UUID.randomUUID();
        this.email = email;
        this.motDePasse = motDePasse;
        this.role = role;
        this.creeLe = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getMotDePasse() {
        return motDePasse;
    }

    public void setMotDePasse(String motDePasse) {
        this.motDePasse = motDePasse;
    }

    public Role getRole() {
        return role;
    }

    public Instant getCreeLe() {
        return creeLe;
    }
}
