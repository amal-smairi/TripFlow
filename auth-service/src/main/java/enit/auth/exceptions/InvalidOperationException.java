package enit.auth.exceptions;

/** Demande invalide (HTTP 400). */
public class InvalidOperationException extends Exception {
    public InvalidOperationException(String msg) {
        super(msg);
    }
}
