package enit.paiement.exceptions;

/** Demande en conflit avec l'etat existant (HTTP 409). */
public class ConflitException extends Exception {
    public ConflitException(String msg) {
        super(msg);
    }
}
