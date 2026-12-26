package enit.tour.exceptions;

/** L'action demandee est incompatible avec l'etat actuel de la reservation. */
public class ConflitException extends Exception {
    public ConflitException(String message) {
        super(message);
    }
}
