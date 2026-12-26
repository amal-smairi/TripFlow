package enit.tour.client;

import java.io.StringReader;
import java.util.UUID;
import javax.json.Json;
import javax.json.JsonObject;
import javax.json.JsonReader;

/** Ce que tour-service retient d'une reponse de paiement-service. Les champs absents valent null. */
final class ReponsePaiement {

    final UUID paiementId;
    final UUID remboursementId;
    final String statut;

    private ReponsePaiement(UUID paiementId, UUID remboursementId, String statut) {
        this.paiementId = paiementId;
        this.remboursementId = remboursementId;
        this.statut = statut;
    }

    /** champId : "id" pour un paiement, "paiementId" pour une annulation. */
    static ReponsePaiement lire(String json, String champId) {
        try (JsonReader lecteur = Json.createReader(new StringReader(json))) {
            JsonObject o = lecteur.readObject();
            return new ReponsePaiement(uuid(o, champId), uuid(o, "remboursementId"), o.getString("statut", null));
        }
    }

    private static UUID uuid(JsonObject o, String champ) {
        String v = o.getString(champ, null);
        return v == null ? null : UUID.fromString(v);
    }
}
