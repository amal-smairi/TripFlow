import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.time.*;
import java.util.*;

/**
 * Prepare HTTPS en local, dans ~/tripflow/tls (ou le dossier donne en argument) :
 *   java scripts/Certificats.java
 *   certificat.pem   certificat auto-signe pour localhost, commun a tous les services
 *   cle-privee.pem   sa cle, lisible par l'utilisateur seul
 *   confiance.jks    les autorites du JDK + ce certificat, pour les appels entre services
 * Ne fait rien si le certificat est encore valable 30 jours.
 */
public class Certificats {

    public static void main(String[] args) throws Exception {
        Path dossier = args.length > 0 ? Paths.get(args[0])
                : Paths.get(System.getProperty("user.home"), "tripflow", "tls");
        Files.createDirectories(dossier);
        if (valable(dossier)) {
            System.out.println("Certificat deja present dans " + dossier);
            return;
        }
        char[] mdp = UUID.randomUUID().toString().toCharArray();
        Path temporaire = dossier.resolve("temporaire.p12");
        Files.deleteIfExists(temporaire);
        try {
            keytool(new String(mdp), temporaire);
            KeyStore p12 = lire(temporaire, "PKCS12", mdp);
            X509Certificate certificat = (X509Certificate) p12.getCertificate("tripflow");
            ecrirePrive(dossier.resolve("cle-privee.pem"),
                    pem("PRIVATE KEY", p12.getKey("tripflow", mdp).getEncoded()));

            // garder les autorites du JDK : Maven et l'envoi d'emails en ont besoin
            Path cacerts = Paths.get(System.getProperty("java.home"), "lib", "security", "cacerts");
            KeyStore confiance = KeyStore.getInstance("JKS");
            confiance.load(null, null);
            KeyStore jdk = lire(cacerts, KeyStore.getDefaultType(), "changeit".toCharArray());
            for (String alias : Collections.list(jdk.aliases())) {
                if (jdk.isCertificateEntry(alias)) {
                    confiance.setCertificateEntry(alias, jdk.getCertificate(alias));
                }
            }
            confiance.setCertificateEntry("tripflow", certificat);
            try (OutputStream s = Files.newOutputStream(dossier.resolve("confiance.jks"))) {
                // ne contient que des certificats publics
                confiance.store(s, "changeit".toCharArray());
            }
            // ecrit en dernier : sa presence signifie que tout est pret
            Files.write(dossier.resolve("certificat.pem"), pem("CERTIFICATE", certificat.getEncoded()));
        } finally {
            Files.deleteIfExists(temporaire);
        }
        System.out.println("Certificat cree dans " + dossier);
    }

    private static boolean valable(Path dossier) throws Exception {
        Path certificat = dossier.resolve("certificat.pem");
        if (!Files.exists(certificat) || !Files.exists(dossier.resolve("cle-privee.pem"))
                || !Files.exists(dossier.resolve("confiance.jks"))) {
            return false;
        }
        try (InputStream s = Files.newInputStream(certificat)) {
            X509Certificate c = (X509Certificate) java.security.cert.CertificateFactory.getInstance("X.509")
                    .generateCertificate(s);
            return c.getNotAfter().toInstant().isAfter(Instant.now().plus(Duration.ofDays(30)));
        }
    }

    private static void keytool(String mdp, Path sortie) throws Exception {
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
        ProcessBuilder b = new ProcessBuilder(
                Paths.get(System.getProperty("java.home"), "bin", windows ? "keytool.exe" : "keytool").toString(),
                "-genkeypair", "-alias", "tripflow", "-keyalg", "RSA", "-keysize", "2048", "-validity", "365",
                "-dname", "CN=localhost, O=TripFlow", "-ext", "SAN=dns:localhost,ip:127.0.0.1",
                "-storetype", "PKCS12", "-keystore", sortie.toString(), "-storepass:env", "TRIPFLOW_MDP");
        // par l'environnement : la ligne de commande est visible des autres utilisateurs
        b.environment().put("TRIPFLOW_MDP", mdp);
        Process p = b.redirectErrorStream(true).start();
        String texte = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) {
            throw new IllegalStateException("keytool : " + texte);
        }
    }

    private static KeyStore lire(Path fichier, String type, char[] mdp) throws Exception {
        KeyStore k = KeyStore.getInstance(type);
        try (InputStream s = Files.newInputStream(fichier)) {
            k.load(s, mdp);
        }
        return k;
    }

    private static byte[] pem(String type, byte[] contenu) {
        return ("-----BEGIN " + type + "-----\n"
                + Base64.getMimeEncoder(64, new byte[] { '\n' }).encodeToString(contenu)
                + "\n-----END " + type + "-----\n").getBytes(StandardCharsets.US_ASCII);
    }

    private static void ecrirePrive(Path fichier, byte[] contenu) throws IOException {
        Files.deleteIfExists(fichier);
        try {
            Files.createFile(fichier,
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        } catch (UnsupportedOperationException e) {
            // Windows : le dossier personnel est deja reserve a l'utilisateur
            Files.createFile(fichier);
        }
        Files.write(fichier, contenu, StandardOpenOption.TRUNCATE_EXISTING);
    }
}
