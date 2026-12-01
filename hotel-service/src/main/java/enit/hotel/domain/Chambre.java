package enit.hotel.domain;

import java.util.UUID;

import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

@Entity
@Table(name = "Chambres")
public class Chambre {

    @Id
    private UUID id;
    private String type;
    private int capacite;
    private int nombreDispo;

    public Chambre() {
    }

    public Chambre(UUID id, String type, int capacite, int nombreDispo) {
        this.id = id;
        this.type = type;
        this.capacite = capacite;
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
        Chambre other = (Chambre) obj;
        return id == null ? other.id == null : id.equals(other.id);
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public int getCapacite() {
        return capacite;
    }

    public void setCapacite(int capacite) {
        this.capacite = capacite;
    }

    public int getNombreDispo() {
        return nombreDispo;
    }

    public void setNombreDispo(int nombreDispo) {
        this.nombreDispo = nombreDispo;
    }
}
