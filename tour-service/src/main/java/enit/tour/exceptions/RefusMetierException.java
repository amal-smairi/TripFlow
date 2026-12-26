package enit.tour.exceptions;

/** Le service a repondu 4xx : l'operation est refusee, rien n'a ete modifie. */
public class RefusMetierException extends Exception {
    public RefusMetierException(String message) {
        super(message);
    }
}
