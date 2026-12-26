package enit.tour.exceptions;

/** La requete est partie mais la reponse manque : l'operation a PEUT-ETRE ete executee. */
public class ResultatIncertainException extends Exception {
    public ResultatIncertainException(String message) {
        super(message);
    }
}
