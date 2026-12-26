package enit.paiement.exceptions;

/** Rendue en HTTP 400 par InvalidOperationExceptionMapper, comme avant. */
public class SoldeInsuffisantException extends InvalidOperationException {
    public SoldeInsuffisantException(String msg) {
        super(msg);
    }
}
