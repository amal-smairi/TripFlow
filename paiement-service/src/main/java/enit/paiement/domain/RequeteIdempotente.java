package enit.paiement.domain;

import java.time.Instant;
import java.util.UUID;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/** Trace d'une requete deja executee. La cle primaire interdit de l'enregistrer deux fois. */
@Entity
@Table(name = "RequetesIdempotentes")
public class RequeteIdempotente {

    @Id
    @Column(length = 100)
    private String cle;
    /** operation et parametres : une cle ne peut pas servir a une autre demande. */
    @Column(nullable = false, length = 1000)
    private String empreinte;
    private UUID ressourceId;
    private Instant creeLe;

    public RequeteIdempotente() {
    }

    public RequeteIdempotente(String cle, String empreinte, UUID ressourceId) {
        this.cle = cle;
        this.empreinte = empreinte;
        this.ressourceId = ressourceId;
        this.creeLe = Instant.now();
    }

    public String getEmpreinte() {
        return empreinte;
    }

    public UUID getRessourceId() {
        return ressourceId;
    }
}
