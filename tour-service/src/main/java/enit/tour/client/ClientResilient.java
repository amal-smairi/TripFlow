package enit.tour.client;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import enit.tour.exceptions.RefusMetierException;
import enit.tour.exceptions.ResultatIncertainException;
import enit.tour.exceptions.ServiceIndisponibleException;

/**
 * Appelle UN microservice avec timeout, retry et circuit breaker.
 * Une instance par service : une panne de l'hotel n'ouvre pas le circuit du vol.
 */
public class ClientResilient {

    private final String nom;
    private final String url;
    private final int timeoutMs;
    private final int tentatives;
    private final long attenteMs;
    private final Disjoncteur disjoncteur;
    private final HttpClient http;

    public ClientResilient(String nom, String url, int timeoutMs, int tentatives, long attenteMs,
            Disjoncteur disjoncteur) {
        this.nom = nom;
        this.url = url;
        this.timeoutMs = timeoutMs;
        this.tentatives = tentatives;
        this.attenteMs = attenteMs;
        this.disjoncteur = disjoncteur;
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(timeoutMs))
                .build();
    }

    /** Operation NON idempotente (vol, hotel) : on ne reessaie que si la connexion n'a pas pu s'ouvrir. */
    public void post(String chemin)
            throws RefusMetierException, ServiceIndisponibleException, ResultatIncertainException {
        envoyer(chemin, null, null, false);
    }

    /**
     * Operation idempotente (paiement) : la rejouer ne change rien, on reessaie donc aussi apres un
     * timeout ou une erreur 5xx. Renvoie le corps de la reponse.
     */
    public String postIdempotent(String chemin, String corps, String cle)
            throws RefusMetierException, ServiceIndisponibleException, ResultatIncertainException {
        return envoyer(chemin, corps, cle, true);
    }

    private String envoyer(String chemin, String corps, String cle, boolean idempotent)
            throws RefusMetierException, ServiceIndisponibleException, ResultatIncertainException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url + chemin))
                .timeout(Duration.ofMillis(timeoutMs))
                .header("Content-Type", "application/json")
                .POST(corps == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(corps));
        if (cle != null) {
            b.header("Idempotency-Key", cle);
        }
        HttpRequest requete = b.build();

        // non null des qu'une requete est partie sans reponse : on ne peut plus affirmer "rien n'a ete fait"
        ResultatIncertainException incertain = null;
        for (int essai = 1; essai <= tentatives; essai++) {
            if (!disjoncteur.autorise()) {
                if (incertain != null) {
                    throw incertain;
                }
                throw new ServiceIndisponibleException("service " + nom + " indisponible (circuit ouvert)");
            }
            try {
                HttpResponse<String> reponse = http.send(requete, HttpResponse.BodyHandlers.ofString());
                verifier(reponse);
                return reponse.body();
            } catch (ConnectException | HttpConnectTimeoutException e) {
                disjoncteur.echec();
            } catch (IOException e) {
                disjoncteur.echec();
                incertain = new ResultatIncertainException("service " + nom + " : pas de reponse apres l'envoi");
                if (!idempotent) {
                    throw incertain;
                }
            } catch (ResultatIncertainException e) {
                incertain = e;
                if (!idempotent) {
                    throw e;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ResultatIncertainException("service " + nom + " : appel interrompu");
            }
            // jitter : evite que plusieurs clients reessaient en meme temps
            attendre(attenteMs * essai + java.util.concurrent.ThreadLocalRandom.current().nextLong(100));
        }
        if (incertain != null) {
            throw incertain;
        }
        throw new ServiceIndisponibleException("service " + nom + " injoignable");
    }

    private void verifier(HttpResponse<String> reponse)
            throws RefusMetierException, ResultatIncertainException {
        int code = reponse.statusCode();
        if (code >= 500) {
            disjoncteur.echec();
            throw new ResultatIncertainException("service " + nom + " : erreur " + code);
        }
        // un refus 4xx prouve que le service fonctionne : ce n'est pas une panne
        disjoncteur.succes();
        if (code >= 400) {
            String message = reponse.body();
            boolean lisible = message != null && !message.isBlank() && message.length() <= 150;
            throw new RefusMetierException(nom + " : " + (lisible ? message : "refus " + code));
        }
    }

    private void attendre(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
