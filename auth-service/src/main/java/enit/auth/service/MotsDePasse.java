package enit.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

import org.wildfly.security.password.Password;
import org.wildfly.security.password.PasswordFactory;
import org.wildfly.security.password.WildFlyElytronPasswordProvider;
import org.wildfly.security.password.util.ModularCrypt;

import enit.auth.exceptions.InvalidOperationException;
import io.quarkus.elytron.security.common.BcryptUtil;

/** Empreintes bcrypt des mots de passe. */
final class MotsDePasse {

    static final int MINIMUM = 8;
    /** bcrypt ignore tout ce qui depasse 72 octets : on refuse plutot que de tronquer */
    static final int MAXIMUM_OCTETS = 72;

    private static final WildFlyElytronPasswordProvider ELYTRON = new WildFlyElytronPasswordProvider();

    private MotsDePasse() {
    }

    static void valider(String clair) throws InvalidOperationException {
        if (clair == null || clair.length() < MINIMUM
                || clair.getBytes(StandardCharsets.UTF_8).length > MAXIMUM_OCTETS) {
            throw new InvalidOperationException("le mot de passe doit avoir au moins " + MINIMUM
                    + " caracteres et au plus " + MAXIMUM_OCTETS + " octets");
        }
    }

    static String hacher(String clair) {
        return BcryptUtil.bcryptHash(clair);
    }

    static boolean correspond(String clair, String empreinte) {
        try {
            Password lu = ModularCrypt.decode(empreinte);
            PasswordFactory fabrique = PasswordFactory.getInstance(lu.getAlgorithm(), ELYTRON);
            return fabrique.verify(fabrique.translate(lu), clair.toCharArray());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("empreinte de mot de passe illisible", e);
        }
    }
}
