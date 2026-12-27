package enit.auth.exceptions;

/** Identifiants ou jeton refuses (HTTP 401). Le message ne dit jamais lequel est faux. */
public class AuthentificationException extends Exception {
    public AuthentificationException(String msg) {
        super(msg);
    }
}
