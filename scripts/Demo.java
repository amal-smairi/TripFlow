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
 * Le resultat est aussi ecrit dans docs/preuves/. Les jetons ne sont ni affiches ni enregistres.
 *
 * Le mot de passe ADMIN est lu dans ~/tripflow/auth/admin.password (cree par auth-service) ou dans la
 * variable AUTH_ADMIN_MOT_DE_PASSE. Services demarres en HTTPS : java -Dhttps=true scripts/Demo.java
 * Autre adresse pour un service : java -Dvol=http://hote:port scripts/Demo.java
 */
public class Demo {

    static final boolean HTTPS = Boolean.getBoolean("https");
    static {
        if (HTTPS && System.getProperty("javax.net.ssl.trustStore") == null) {
            // cree par scripts/Certificats.java
            System.setProperty("javax.net.ssl.trustStore",
                    Paths.get(System.getProperty("user.home"), "tripflow", "tls", "confiance.jks").toString());
        }
    }

    /** service n : port 808n en HTTP, 844n en HTTPS */
    static String adresse(String service, int n) {
        return System.getProperty(service, HTTPS ? "https://localhost:844" + n : "http://localhost:808" + n);
    }

    static final String PAIEMENTS = adresse("paiement", 1) + "/api/paiements";
    static final String PAIEMENT = adresse("paiement", 1) + "/api/comptes";
    static final String HOTEL = adresse("hotel", 2) + "/api/v2/chambres";
    static final String VOL = adresse("vol", 3) + "/api/v2/vols";
    static final String TOUR = adresse("tour", 4) + "/api/v1/tours";
    static final String AUTH = adresse("auth", 5) + "/api/auth";
    static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    static final StringBuilder RAPPORT = new StringBuilder();
    static int echecs;

    static String vol, chambre, chambrePleine, compte;

    /** Une personne connectee. Ses jetons restent en memoire. */
    static class Session {
        String acces, rafraichissement, id;
    }

    static Session admin, client, autreClient;

    public static void main(String[] args) throws Exception {
        boolean panne = args.length > 0 && args[0].equals("panne");
        ecrire("# Preuve d'execution - " + (panne ? "paiement-service arrete" : "scenarios normaux"));
        ecrire("");
        ecrire("Execute le " + LocalDateTime.now().withNano(0));

        String suffixe = Long.toString(System.currentTimeMillis());
        admin = connecter(System.getenv().getOrDefault("AUTH_ADMIN_EMAIL", "admin@tripflow.local"), motDePasseAdmin());
        client = inscrire("client-" + suffixe + "@exemple.tn");
        autreClient = inscrire("autre-" + suffixe + "@exemple.tn");
        vol = creer(VOL, "{\"numero\":\"TU-" + suffixe + "\",\"nombreDispo\":5}");
        chambre = creer(HOTEL, "{\"type\":\"double\",\"capacite\":2,\"nombreDispo\":5}");
        chambrePleine = creer(HOTEL, "{\"type\":\"suite\",\"capacite\":2,\"nombreDispo\":0}");

        if (panne) {
            compte = UUID.randomUUID().toString();
            scenario("Paiement arrete : vol et hotel sont liberes",
                    reserver(chambre, 300, null), 503, "ANNULEE", 5, 5, null);
        } else {
            compte = creer(PAIEMENT, "{\"numero\":\"CPT-" + suffixe + "\",\"solde\":1000,\"proprietaireId\":\""
                    + client.id + "\"}");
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
                    appel("POST", TOUR + "/" + champ(premiere.body(), "id") + "/annuler", null, null, client),
                    200, "ANNULEE", 5, 5, 1000.0);
            ecrire("");
            ecrire("## Trace du paiement de la reservation 1");
            ecrire(appel("GET", PAIEMENTS + "/reservation/"
                    + champ(premiere.body(), "id"), null, null, admin).body());
            securite(champ(premiere.body(), "id"));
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

    /** Ce que l'authentification doit refuser. */
    static void securite(String reservation) throws Exception {
        ecrire("");
        ecrire("## Authentification");
        ecrire("");
        ecrire("| Verification | Attendu | Obtenu | |");
        ecrire("|---|---|---|---|");
        String demande = demande(chambre, 300);
        verifier("Reserver sans jeton", 401, appel("POST", TOUR, demande, null, null));
        Session faux = new Session();
        faux.acces = client.acces.substring(0, client.acces.lastIndexOf('.')) + ".c2lnbmF0dXJl";
        verifier("Reserver avec un jeton falsifie", 401, appel("POST", TOUR, demande, null, faux));
        verifier("Mot de passe incorrect", 401, appel("POST", AUTH + "/login",
                "{\"email\":\"admin@tripflow.local\",\"motDePasse\":\"mauvais-mot-de-passe\"}", null, null));
        verifier("Lire la reservation d'un autre client", 403,
                appel("GET", TOUR + "/" + reservation, null, null, autreClient));
        verifier("Annuler la reservation d'un autre client", 403,
                appel("POST", TOUR + "/" + reservation + "/annuler", null, null, autreClient));
        verifier("Consulter le compte d'un autre client", 403,
                appel("GET", PAIEMENT + "/" + compte, null, null, autreClient));
        verifier("Payer avec le compte d'un autre client (tout est annule)", 409,
                appel("POST", TOUR, demande, null, autreClient));
        verifier("Client qui credite son compte", 403,
                appel("POST", PAIEMENT + "/" + compte + "/crediter?montant=1", null, null, client));
        verifier("Client qui debite sans passer par la saga", 403,
                appel("POST", PAIEMENT + "/" + compte + "/debiter?montant=1", null, null, client));
        verifier("Client qui prend une place directement", 403,
                appel("POST", VOL + "/" + vol + "/reserver", null, null, client));
        verifier("Consulter les vols sans jeton", 200, appel("GET", VOL, null, null, null));

        String ancien = client.rafraichissement;
        HttpResponse<String> r = jeton("refresh", ancien);
        verifier("Renouveler les jetons", 200, r);
        client.acces = champ(r.body(), "accessToken");
        client.rafraichissement = champ(r.body(), "refreshToken");
        verifier("Utiliser le nouveau jeton", 200, appel("GET", TOUR, null, null, client));
        verifier("Se deconnecter", 204, jeton("logout", client.rafraichissement));
        verifier("Renouveler apres la deconnexion", 401, jeton("refresh", client.rafraichissement));
        String soldeLu = champ(appel("GET", PAIEMENT + "/" + compte, null, null, admin).body(), "solde");
        String sieges = champ(appel("GET", VOL + "/" + vol, null, null, null).body(), "nombreDispo");
        boolean intact = Double.parseDouble(soldeLu) == 1000 && "5".equals(sieges);
        echecs += intact ? 0 : 1;
        ecrire("");
        ecrire("Apres ces refus : solde " + soldeLu + " (attendu 1000), sieges " + sieges + " (attendu 5) - "
                + (intact ? "CONFORME" : "NON CONFORME"));
    }

    static void verifier(String titre, int attendu, HttpResponse<String> r) {
        boolean ok = r.statusCode() == attendu;
        echecs += ok ? 0 : 1;
        ecrire("| " + titre + " | " + attendu + " | " + r.statusCode() + " | " + (ok ? "CONFORME" : "NON CONFORME")
                + " |");
    }

    static HttpResponse<String> jeton(String action, String refreshToken) throws Exception {
        return appel("POST", AUTH + "/" + action, "{\"refreshToken\":\"" + refreshToken + "\"}", null, null);
    }

    static Session inscrire(String email) throws Exception {
        String mdp = UUID.randomUUID().toString();
        HttpResponse<String> r = appel("POST", AUTH + "/register", identifiants(email, mdp), null, null);
        if (r.statusCode() != 201) {
            throw new IllegalStateException("inscription : " + r.statusCode() + " " + r.body());
        }
        Session s = connecter(email, mdp);
        s.id = champ(r.body(), "id");
        return s;
    }

    static Session connecter(String email, String motDePasse) throws Exception {
        HttpResponse<String> r = appel("POST", AUTH + "/login", identifiants(email, motDePasse), null, null);
        if (r.statusCode() != 200) {
            throw new IllegalStateException("connexion de " + email + " : " + r.statusCode() + " " + r.body());
        }
        Session s = new Session();
        s.acces = champ(r.body(), "accessToken");
        s.rafraichissement = champ(r.body(), "refreshToken");
        return s;
    }

    static String identifiants(String email, String motDePasse) {
        return "{\"email\":\"" + email + "\",\"motDePasse\":\"" + motDePasse + "\"}";
    }

    static String motDePasseAdmin() throws Exception {
        String mdp = System.getenv("AUTH_ADMIN_MOT_DE_PASSE");
        return mdp != null ? mdp : Files.readString(Paths.get(
                System.getProperty("auth.dossier", System.getProperty("user.home") + "/tripflow/auth"),
                "admin.password")).trim();
    }

    static void scenario(String titre, HttpResponse<String> rep, int code, String statut,
            int sieges, int chambres, Double solde) throws Exception {
        String s = champ(rep.body(), "statut");
        String siegesLus = champ(appel("GET", VOL + "/" + vol, null, null, null).body(), "nombreDispo");
        String chambresLues = champ(appel("GET", HOTEL + "/" + chambre, null, null, null).body(), "nombreDispo");
        String soldeLu = solde == null ? null
                : champ(appel("GET", PAIEMENT + "/" + compte, null, null, client).body(), "solde");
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
        return appel("POST", TOUR, demande(chambreId, montant), cle, client);
    }

    static String demande(String chambreId, int montant) {
        return "{\"volId\":\"" + vol + "\",\"chambreId\":\"" + chambreId
                + "\",\"compteId\":\"" + compte + "\",\"montant\":" + montant + "}";
    }

    /** Vols, chambres et comptes sont crees par l'administrateur. */
    static String creer(String url, String json) throws Exception {
        HttpResponse<String> r = appel("POST", url, json, null, admin);
        if (r.statusCode() >= 300) {
            throw new IllegalStateException(url + " a repondu " + r.statusCode() + " : " + r.body());
        }
        return champ(r.body(), "id");
    }

    static HttpResponse<String> appel(String methode, String url, String json, String cle, Session s)
            throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .method(methode, json == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json));
        if (cle != null) {
            b.header("Idempotency-Key", cle);
        }
        if (s != null) {
            b.header("Authorization", "Bearer " + s.acces);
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
