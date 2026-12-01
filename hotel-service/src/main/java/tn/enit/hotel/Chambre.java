package tn.enit.hotel;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Entity;

@Entity
public class Chambre extends PanacheEntity {
    public String type;       // simple, double, suite...
    public int capacite;      // nombre de personnes
    public int nombreDispo;   // chambres disponibles de ce type
}
