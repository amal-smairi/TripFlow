package enit.auth.exceptions;

/** Email deja utilise (HTTP 409). */
public class ConflitException extends Exception {
    public ConflitException(String msg) {
        super(msg);
    }
}
