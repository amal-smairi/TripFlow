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
import javax.net.ssl.SSLHandshakeException;

/** Appels REST vers les trois services (client HTTP du JDK 11). */
public class PartenairesHttp implements Partenaires {

    private final String paiement;
    private final String hotel;
    private final String vol;
    private final Duration timeout;
    private final HttpClient client;
    private final JetonService jetons;

    public PartenairesHttp(String paiement, String hotel, String vol, Duration timeout, JetonService jetons) {
        this.paiement = paiement;
        this.hotel = hotel;
        this.vol = vol;
        this.timeout = timeout;
        this.jetons = jetons;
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
                        + r.getMontant().toPlainString() + "&clientId=" + r.getClientId();
        }
    }

    @Override
    public Resultat appeler(Operation op, Reservation r) {
        HttpRequest.Builder requete = HttpRequest.newBuilder(URI.create(url(op, r)))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.noBody());
        try {
            String jeton = jetons.obtenir();
            int code = envoyer(requete, jeton);
            if (code == 401) {
                // jeton refuse avant toute execution : on peut rejouer sans risque
                code = envoyer(requete, jetons.remplacer(jeton));
            }
            if (code == 401) {
                return Resultat.INJOIGNABLE;
            }
            if (code >= 200 && code < 300) {
                return Resultat.OK;
            }
            return code >= 400 && code < 500 ? Resultat.REFUS : Resultat.INCONNU;
        } catch (JetonIndisponibleException | ConnectException | HttpConnectTimeoutException e) {
            return Resultat.INJOIGNABLE;
        } catch (IOException e) {
            // certificat HTTPS refuse : la connexion a echoue avant l'envoi de la requete
            boolean certificatRefuse = e instanceof SSLHandshakeException
                    || e.getCause() instanceof SSLHandshakeException;
            return certificatRefuse ? Resultat.INJOIGNABLE : Resultat.INCONNU;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Resultat.INCONNU;
        }
    }

    private int envoyer(HttpRequest.Builder requete, String jeton) throws IOException, InterruptedException {
        return client.send(requete.setHeader("Authorization", "Bearer " + jeton).build(),
                HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
