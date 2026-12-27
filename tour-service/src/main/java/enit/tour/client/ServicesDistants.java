package enit.tour.client;

import java.nio.file.Paths;
import java.time.Duration;
import java.util.Optional;

import javax.annotation.PostConstruct;
import javax.enterprise.context.ApplicationScoped;
import javax.json.Json;
import javax.json.JsonObjectBuilder;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import enit.tour.domain.Etape;
import enit.tour.domain.ReservationTour;
import enit.tour.exceptions.RefusMetierException;
import enit.tour.exceptions.ResultatIncertainException;
import enit.tour.exceptions.ServiceIndisponibleException;

/** Associe a chaque etape de la saga son action et sa compensation dans le service concerne. */
@ApplicationScoped
public class ServicesDistants {

    @ConfigProperty(name = "services.vol.url")
    String urlVol;
    @ConfigProperty(name = "services.hotel.url")
    String urlHotel;
    @ConfigProperty(name = "services.paiement.url")
    String urlPaiement;
    @ConfigProperty(name = "resilience.timeout-ms")
    int timeoutMs;
    @ConfigProperty(name = "resilience.tentatives")
    int tentatives;
    @ConfigProperty(name = "resilience.attente-ms")
    long attenteMs;
    @ConfigProperty(name = "resilience.disjoncteur.seuil")
    int seuil;
    @ConfigProperty(name = "resilience.disjoncteur.ouverture-ms")
    long ouvertureMs;
    @ConfigProperty(name = "auth.url")
    String urlAuth;
    @ConfigProperty(name = "auth.service.nom")
    String nomService;
    @ConfigProperty(name = "auth.service.secret")
    Optional<String> secret;
    @ConfigProperty(name = "auth.service.fichier-secret")
    String fichierSecret;

    ClientResilient vol;
    ClientResilient hotel;
    ClientResilient paiement;
    private JetonService jetons;

    @PostConstruct
    void init() {
        jetons = new JetonService(urlAuth, nomService, secret, Paths.get(fichierSecret),
                Duration.ofMillis(timeoutMs));
        vol = client("vol", urlVol);
        hotel = client("hotel", urlHotel);
        paiement = client("paiement", urlPaiement);
    }

    private ClientResilient client(String nom, String url) {
        return new ClientResilient(nom, url, timeoutMs, tentatives, attenteMs,
                new Disjoncteur(seuil, ouvertureMs), jetons);
    }

    public void executer(Etape etape, ReservationTour r)
            throws RefusMetierException, ServiceIndisponibleException, ResultatIncertainException {
        switch (etape) {
            case VOL:
                vol.post("/" + r.getVolId() + "/reserver");
                break;
            case HOTEL:
                hotel.post("/" + r.getChambreId() + "/reserver");
                break;
            default:
                payer(r);
        }
    }

    public void compenser(Etape etape, ReservationTour r)
            throws RefusMetierException, ServiceIndisponibleException, ResultatIncertainException {
        switch (etape) {
            case VOL:
                vol.post("/" + r.getVolId() + "/liberer");
                break;
            case HOTEL:
                hotel.post("/" + r.getChambreId() + "/liberer");
                break;
            default:
                annulerPaiement(r);
        }
    }

    private void payer(ReservationTour r)
            throws RefusMetierException, ServiceIndisponibleException, ResultatIncertainException {
        JsonObjectBuilder corps = Json.createObjectBuilder()
                .add("compteId", r.getCompteId().toString())
                .add("reservationId", r.getId().toString())
                .add("montant", r.getMontant())
                .add("methodePaiement", "SOLDE_COMPTE")
                .add("description", "reservation de tour " + r.getId())
                // paiement-service verifie que le compte appartient bien a ce client
                .add("clientId", r.getClientId().toString());
        ReponsePaiement p = lire(paiement.postIdempotent("", corps.build().toString(), "paiement-" + r.getId()), "id");
        r.setPaiementId(p.paiementId);
        // un solde insuffisant donne 201 avec le statut REFUSE : le code HTTP ne suffit pas
        if (!"REUSSI".equals(p.statut)) {
            throw new RefusMetierException("paiement : " + p.statut + " (solde insuffisant ?)");
        }
    }

    private void annulerPaiement(ReservationTour r)
            throws RefusMetierException, ServiceIndisponibleException, ResultatIncertainException {
        String chemin = "/reservation/" + r.getId() + "/annulation?compteId=" + r.getCompteId();
        ReponsePaiement p = lire(paiement.postIdempotent(chemin, null, null), "paiementId");
        // paiement confirme (ou ancienne reservation) mais inconnu : ne pas annoncer un remboursement
        if (p.paiementId == null && !r.paiementJamaisConfirme()) {
            throw new RefusMetierException("paiement : aucun paiement trouve, remboursement a verifier");
        }
        if (p.paiementId != null) {
            r.setPaiementId(p.paiementId);
        }
        r.setRemboursementId(p.remboursementId);
    }

    private ReponsePaiement lire(String json, String champId) throws ResultatIncertainException {
        try {
            return ReponsePaiement.lire(json, champId);
        } catch (RuntimeException e) {
            throw new ResultatIncertainException("paiement : reponse illisible");
        }
    }
}
