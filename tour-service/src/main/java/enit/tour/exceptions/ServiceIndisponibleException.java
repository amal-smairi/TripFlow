package enit.tour.exceptions;

/** Le service n'a pas pu etre joint : on est SUR que l'operation n'a pas ete executee. */
public class ServiceIndisponibleException extends Exception {
    public ServiceIndisponibleException(String message) {
        super(message);
    }
}
