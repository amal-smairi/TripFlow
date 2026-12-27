package enit.reservation.saga;

/** auth-service n'a pas pu fournir de jeton : l'appel au partenaire n'est jamais parti. */
public class JetonIndisponibleException extends Exception {
    public JetonIndisponibleException(String msg) {
        super(msg);
    }
}
