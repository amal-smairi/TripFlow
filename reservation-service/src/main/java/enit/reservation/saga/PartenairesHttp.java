package enit.reservation.saga;

import enit.reservation.domain.Reservation;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Appels REST vers les trois services (client HTTP du JDK 11). */
public class PartenairesHttp implements Partenaires {

    private final String paiement;
    private final String hotel;
    private final String vol;
    private final Duration timeout;
    private final HttpClient client;

    public PartenairesHttp(String paiement, String hotel, String vol, Duration timeout) {
        this.paiement = paiement;
        this.hotel = hotel;
        this.vol = vol;
        this.timeout = timeout;
        this.client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(timeout)
                .build();
    }

    private String url(Operation op, Reservation r) {
        switch (op) {
            case RESERVER_VOL:
                return vol + "/api/v2/vols/" + r.getVolId() + "/reserver";
            case LIBERER_VOL:
                return vol + "/api/v2/vols/" + r.getVolId() + "/liberer";
            case RESERVER_HOTEL:
                return hotel + "/api/v2/chambres/" + r.getChambreId() + "/reserver";
            case LIBERER_HOTEL:
                return hotel + "/api/v2/chambres/" + r.getChambreId() + "/liberer";
            default:
                return paiement + "/api/comptes/" + r.getCompteId() + "/debiter?montant="
                        + r.getMontant().toPlainString();
        }
    }

    @Override
    public Resultat appeler(Operation op, Reservation r) {
        HttpRequest requete = HttpRequest.newBuilder(URI.create(url(op, r)))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        try {
            int code = client.send(requete, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (code >= 200 && code < 300) {
                return Resultat.OK;
            }
            return code >= 400 && code < 500 ? Resultat.REFUS : Resultat.INCONNU;
        } catch (ConnectException | HttpConnectTimeoutException e) {
            return Resultat.INJOIGNABLE;
        } catch (IOException e) {
            return Resultat.INCONNU;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Resultat.INCONNU;
        }
    }
}
