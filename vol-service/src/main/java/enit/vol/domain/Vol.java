package enit.vol.domain;

import java.util.UUID;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

@Entity
@Table(name = "Vols")
public class Vol {

    @Id
    private UUID id;
    @Column(nullable = false, unique = true)
    private String numero;
    private int nombreDispo;

    public Vol() {
    }

    public Vol(UUID id, String numero, int nombreDispo) {
        this.id = id;
        this.numero = numero;
        this.nombreDispo = nombreDispo;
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
        Vol other = (Vol) obj;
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

    public int getNombreDispo() {
        return nombreDispo;
    }

    public void setNombreDispo(int nombreDispo) {
        this.nombreDispo = nombreDispo;
    }
}
