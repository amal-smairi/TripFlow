package enit.tour.client;

import javax.annotation.PostConstruct;
import javax.enterprise.context.ApplicationScoped;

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

    ClientResilient vol;
    ClientResilient hotel;
    ClientResilient paiement;

    @PostConstruct
    void init() {
        vol = client("vol", urlVol);
        hotel = client("hotel", urlHotel);
        paiement = client("paiement", urlPaiement);
    }

    private ClientResilient client(String nom, String url) {
        return new ClientResilient(nom, url, timeoutMs, tentatives, attenteMs,
                new Disjoncteur(seuil, ouvertureMs));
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
                paiement.post("/" + r.getCompteId() + "/debiter?montant=" + r.getMontant().toPlainString());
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
                paiement.post("/" + r.getCompteId() + "/crediter?montant=" + r.getMontant().toPlainString());
        }
    }
}
