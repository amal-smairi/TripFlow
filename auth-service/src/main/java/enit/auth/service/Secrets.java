package enit.auth.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.PostConstruct;
import javax.enterprise.context.ApplicationScoped;

import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Cle de signature et secrets des services. Generes au premier demarrage dans {auth.dossier},
 * lisibles par l'utilisateur seul, puis relus : les jetons restent valides apres un redemarrage.
 */
@ApplicationScoped
public class Secrets {

    private static final SecureRandom HASARD = new SecureRandom();

    @ConfigProperty(name = "auth.dossier")
    String dossier;
    @ConfigProperty(name = "auth.services")
    List<String> services;

    private PrivateKey clePrivee;
    private PublicKey clePublique;
    private String cleId;
    private final Map<String, String> secretsServices = new HashMap<>();

    @PostConstruct
    void init() {
        reserverDossier();
        try {
            KeyFactory rsa = KeyFactory.getInstance("RSA");
            byte[] cle = Base64.getDecoder().decode(lireOuCreer("cle-privee.b64", Secrets::nouvelleCle));
            RSAPrivateCrtKey privee = (RSAPrivateCrtKey) rsa.generatePrivate(new PKCS8EncodedKeySpec(cle));
            clePrivee = privee;
            clePublique = rsa.generatePublic(
                    new RSAPublicKeySpec(privee.getModulus(), privee.getPublicExponent()));
            // l'identifiant change avec la cle : les autres services savent alors relire la cle publique
            cleId = empreinte(Base64.getEncoder().encodeToString(clePublique.getEncoded())).substring(0, 16);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("cle de signature illisible dans " + dossier, e);
        }
        for (String service : services) {
            secretsServices.put(service, lireOuCreer(service + ".secret", Secrets::aleatoire));
        }
    }

    public PrivateKey getClePrivee() {
        return clePrivee;
    }

    public PublicKey getClePublique() {
        return clePublique;
    }

    public String getCleId() {
        return cleId;
    }

    public boolean serviceReconnu(String service, String secret) {
        String attendu = service == null ? null : secretsServices.get(service);
        // comparaison en temps constant
        return attendu != null && secret != null && MessageDigest.isEqual(
                attendu.getBytes(StandardCharsets.UTF_8), secret.getBytes(StandardCharsets.UTF_8));
    }

    public String motDePasseAdmin() {
        return lireOuCreer("admin.password", Secrets::aleatoire);
    }

    /** 256 bits aleatoires, utilisables dans une URL. */
    static String aleatoire() {
        byte[] octets = new byte[32];
        HASARD.nextBytes(octets);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
    }

    static String empreinte(String texte) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(texte.getBytes(StandardCharsets.UTF_8));
            StringBuilder s = new StringBuilder();
            for (byte b : h) {
                s.append(String.format("%02x", b));
            }
            return s.toString();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String nouvelleCle() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            return Base64.getEncoder().encodeToString(g.generateKeyPair().getPrivate().getEncoded());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private String lireOuCreer(String nom, java.util.function.Supplier<String> generateur) {
        Path fichier = Paths.get(dossier, nom);
        try {
            if (!Files.exists(fichier)) {
                creerPrive(fichier);
                Files.write(fichier, generateur.get().getBytes(StandardCharsets.UTF_8),
                        StandardOpenOption.TRUNCATE_EXISTING);
            }
            return new String(Files.readAllBytes(fichier), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            throw new UncheckedIOException("lecture ou creation impossible : " + fichier, e);
        }
    }

    /** Le dossier contient aussi la base des utilisateurs : il est ferme aux autres comptes de la machine. */
    private void reserverDossier() {
        try {
            Path d = Files.createDirectories(Paths.get(dossier));
            Files.setPosixFilePermissions(d, PosixFilePermissions.fromString("rwx------"));
        } catch (UnsupportedOperationException e) {
            // Windows : le dossier personnel est deja reserve a l'utilisateur
        } catch (IOException e) {
            throw new UncheckedIOException("dossier inaccessible : " + dossier, e);
        }
    }

    private static void creerPrive(Path fichier) throws IOException {
        try {
            Files.createFile(fichier,
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        } catch (UnsupportedOperationException e) {
            // Windows : le dossier personnel est deja reserve a l'utilisateur
            Files.createFile(fichier);
        }
    }
}
