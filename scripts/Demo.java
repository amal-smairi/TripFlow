import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/**
 * Demonstration de la saga avec les 4 services demarres (a lancer depuis la racine du projet) :
 *   java scripts/Demo.java          les 5 scenarios normaux
 *   java scripts/Demo.java panne    apres avoir ARRETE paiement-service
 * Le resultat est aussi ecrit dans docs/preuves/.
 */
public class Demo {

    static final String PAIEMENT = "http://localhost:8081/api/comptes";
    static final String HOTEL = "http://localhost:8082/api/v2/chambres";
    static final String VOL = "http://localhost:8083/api/v2/vols";
    static final String TOUR = "http://localhost:8084/api/v1/tours";
    static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    static final StringBuilder RAPPORT = new StringBuilder();
    static int echecs;

    static String vol, chambre, chambrePleine, compte;

    public static void main(String[] args) throws Exception {
        boolean panne = args.length > 0 && args[0].equals("panne");
        ecrire("# Preuve d'execution - " + (panne ? "paiement-service arrete" : "scenarios normaux"));
        ecrire("");
        ecrire("Execute le " + LocalDateTime.now().withNano(0));

        String suffixe = Long.toString(System.currentTimeMillis());
        vol = creer(VOL, "{\"numero\":\"TU-" + suffixe + "\",\"nombreDispo\":5}");
        chambre = creer(HOTEL, "{\"type\":\"double\",\"capacite\":2,\"nombreDispo\":5}");
        chambrePleine = creer(HOTEL, "{\"type\":\"suite\",\"capacite\":2,\"nombreDispo\":0}");

        if (panne) {
            compte = UUID.randomUUID().toString();
            scenario("Paiement arrete : vol et hotel sont liberes",
                    reserver(chambre, 300, null), 503, "ANNULEE", 5, 5, null);
        } else {
            compte = creer(PAIEMENT, "{\"numero\":\"CPT-" + suffixe + "\",\"solde\":1000}");
            String cle = UUID.randomUUID().toString();
            HttpResponse<String> premiere = reserver(chambre, 300, cle);
            scenario("1. Reservation reussie", premiere, 201, "CONFIRMEE", 4, 4, 700.0);
            scenario("2. Meme requete renvoyee avec la meme Idempotency-Key : rien n'est refait",
                    reserver(chambre, 300, cle), 200, "CONFIRMEE", 4, 4, 700.0);
            scenario("3. Solde insuffisant : hotel et vol sont liberes",
                    reserver(chambre, 5000, null), 409, "ANNULEE", 4, 4, 700.0);
            scenario("4. Plus de chambre : le vol est libere, le compte n'est pas touche",
                    reserver(chambrePleine, 300, null), 409, "ANNULEE", 4, 4, 700.0);
            scenario("5. Annulation par le client : tout est rendu",
                    appel("POST", TOUR + "/" + champ(premiere.body(), "id") + "/annuler", null, null),
                    200, "ANNULEE", 5, 5, 1000.0);
            ecrire("");
            ecrire("## Trace du paiement de la reservation 1");
            ecrire(appel("GET", "http://localhost:8081/api/paiements/reservation/"
                    + champ(premiere.body(), "id"), null, null).body());
        }
        ecrire("");
        ecrire(echecs == 0 ? "**Resultat : tous les scenarios sont conformes.**"
                : "**Resultat : " + echecs + " scenario(s) NON conforme(s).**");

        Path dossier = Files.createDirectories(Paths.get("docs", "preuves"));
        Path fichier = dossier.resolve(panne ? "demo-panne.md" : "demo.md");
        Files.write(fichier, RAPPORT.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println("\nEcrit dans " + fichier);
        System.exit(echecs == 0 ? 0 : 1);
    }

    static void scenario(String titre, HttpResponse<String> rep, int code, String statut,
            int sieges, int chambres, Double solde) throws Exception {
        String s = champ(rep.body(), "statut");
        String siegesLus = champ(appel("GET", VOL + "/" + vol, null, null).body(), "nombreDispo");
        String chambresLues = champ(appel("GET", HOTEL + "/" + chambre, null, null).body(), "nombreDispo");
        String soldeLu = solde == null ? null
                : champ(appel("GET", PAIEMENT + "/" + compte, null, null).body(), "solde");
        boolean ok = rep.statusCode() == code && statut.equals(s)
                && String.valueOf(sieges).equals(siegesLus) && String.valueOf(chambres).equals(chambresLues)
                && (solde == null || (soldeLu != null && Double.parseDouble(soldeLu) == solde));
        if (!ok) {
            echecs++;
        }
        ecrire("");
        ecrire("## " + titre);
        ecrire("");
        ecrire("- HTTP " + rep.statusCode() + " (attendu " + code + "), statut " + s + " (attendu " + statut + ")");
        ecrire("- sieges : " + siegesLus + " (attendu " + sieges + "), chambres : " + chambresLues
                + " (attendu " + chambres + ")" + (solde == null ? "" : ", solde : " + soldeLu + " (attendu " + solde + ")"));
        ecrire("- " + (ok ? "CONFORME" : "NON CONFORME"));
        ecrire("");
        ecrire("```json");
        ecrire(rep.body());
        ecrire("```");
    }

    static HttpResponse<String> reserver(String chambreId, int montant, String cle) throws Exception {
        return appel("POST", TOUR, "{\"volId\":\"" + vol + "\",\"chambreId\":\"" + chambreId
                + "\",\"compteId\":\"" + compte + "\",\"montant\":" + montant + "}", cle);
    }

    static String creer(String url, String json) throws Exception {
        HttpResponse<String> r = appel("POST", url, json, null);
        if (r.statusCode() >= 300) {
            throw new IllegalStateException(url + " a repondu " + r.statusCode() + " : " + r.body());
        }
        return champ(r.body(), "id");
    }

    static HttpResponse<String> appel(String methode, String url, String json, String cle) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .method(methode, json == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json));
        if (cle != null) {
            b.header("Idempotency-Key", cle);
        }
        try {
            return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
        } catch (java.net.ConnectException e) {
            throw new IllegalStateException("service non demarre : " + url);
        }
    }

    static String champ(String json, String nom) {
        Matcher m = Pattern.compile("\"" + nom + "\"\\s*:\\s*\"?([^\",}]+)").matcher(json);
        return m.find() ? m.group(1).trim() : null;
    }

    static void ecrire(String ligne) {
        System.out.println(ligne);
        RAPPORT.append(ligne).append("\n");
    }
}
