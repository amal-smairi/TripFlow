package enit.paiement.exceptions;

/** Utilisateur identifie mais non autorise (HTTP 403). */
public class AccesRefuseException extends Exception {
    public AccesRefuseException(String msg) {
        super(msg);
    }
}
