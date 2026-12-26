package enit.tour.client;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import javax.net.ssl.SSLHandshakeException;

import enit.tour.exceptions.RefusMetierException;
import enit.tour.exceptions.ResultatIncertainException;
import enit.tour.exceptions.ServiceIndisponibleException;

/**
 * Appelle UN microservice avec timeout, retry, circuit breaker et jeton SERVICE.
 * Une instance par service : une panne de l'hotel n'ouvre pas le circuit du vol.
 */
public class ClientResilient {

    private final String nom;
    private final String url;
    private final int timeoutMs;
    private final int tentatives;
    private final long attenteMs;
    private final Disjoncteur disjoncteur;
    private final JetonService jetons;
    private final HttpClient http;

    public ClientResilient(String nom, String url, int timeoutMs, int tentatives, long attenteMs,
            Disjoncteur disjoncteur, JetonService jetons) {
        this.nom = nom;
        this.url = url;
        this.timeoutMs = timeoutMs;
        this.tentatives = tentatives;
        this.attenteMs = attenteMs;
        this.disjoncteur = disjoncteur;
        this.jetons = jetons;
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
        // non null des qu'une requete est partie sans reponse : on ne peut plus affirmer "rien n'a ete fait"
        ResultatIncertainException incertain = null;
        String jeton = jetons.obtenir();
        boolean jetonRemplace = false;
        for (int essai = 1; essai <= tentatives; essai++) {
            if (!disjoncteur.autorise()) {
                if (incertain != null) {
                    throw incertain;
                }
                throw new ServiceIndisponibleException("service " + nom + " indisponible (circuit ouvert)");
            }
            try {
                HttpResponse<String> reponse = http.send(avecJeton(b, jeton), HttpResponse.BodyHandlers.ofString());
                if (reponse.statusCode() == 401) {
                    // le service repond, mais il a refuse le jeton avant d'executer quoi que ce soit : on
                    // peut rejouer sans risque, et ce n'est surtout pas un refus metier
                    disjoncteur.succes();
                    if (jetonRemplace) {
                        if (incertain != null) {
                            throw incertain;
                        }
                        throw new ServiceIndisponibleException("service " + nom + " : jeton refuse");
                    }
                    jeton = remplacer(jeton, incertain);
                    jetonRemplace = true;
                    essai--;
                    continue;
                }
                verifier(reponse);
                return reponse.body();
            } catch (ConnectException | HttpConnectTimeoutException e) {
                disjoncteur.echec();
            } catch (IOException e) {
                disjoncteur.echec();
                if (certificatRefuse(e)) {
                    // HTTPS : la connexion a echoue avant l'envoi de la requete, et reessayer ne servirait a rien
                    if (incertain != null) {
                        throw incertain;
                    }
                    throw new ServiceIndisponibleException("service " + nom + " : certificat HTTPS refuse");
                }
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

    private static boolean certificatRefuse(IOException e) {
        return e instanceof SSLHandshakeException || e.getCause() instanceof SSLHandshakeException;
    }

    private static HttpRequest avecJeton(HttpRequest.Builder b, String jeton) {
        return b.setHeader("Authorization", "Bearer " + jeton).build();
    }

    /** Si un envoi precedent est reste sans reponse, l'echec doit rester "incertain". */
    private String remplacer(String refuse, ResultatIncertainException incertain)
            throws ServiceIndisponibleException, ResultatIncertainException {
        try {
            return jetons.remplacer(refuse);
        } catch (ServiceIndisponibleException e) {
            if (incertain != null) {
                throw incertain;
            }
            throw e;
        }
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
