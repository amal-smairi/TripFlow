package enit.paiement.domain;

import java.math.BigDecimal;
import java.util.UUID;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

@Entity
@Table(name = "Comptes")
public class Compte {

    @Id
    private UUID id;
    @Column(unique = true, nullable = false)
    private String numero;
    private BigDecimal solde;
    /** id (auth-service) du client autorise a consulter ce compte et a payer avec */
    private UUID proprietaireId;

    public Compte() {
    }

    public Compte(UUID id, String numero, BigDecimal solde) {
        this.id = id;
        this.numero = numero;
        this.solde = solde;
    }

    @Override
    public int hashCode() {
        return 31 + ((id == null) ? 0 : id.hashCode());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (obj == null || getClass() != obj.getClass())
            return false;
        Compte other = (Compte) obj;
        return id == null ? other.id == null : id.equals(other.id);
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getNumero() {
        return numero;
    }

    public void setNumero(String numero) {
        this.numero = numero;
    }

    public UUID getProprietaireId() {
        return proprietaireId;
    }

    public void setProprietaireId(UUID proprietaireId) {
        this.proprietaireId = proprietaireId;
    }

    public BigDecimal getSolde() {
        return solde;
    }

    public void setSolde(BigDecimal solde) {
        this.solde = solde;
    }
}
