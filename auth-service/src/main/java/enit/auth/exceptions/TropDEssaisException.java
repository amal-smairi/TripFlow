package enit.auth.exceptions;

/** Trop d'essais rapproches (HTTP 429). */
public class TropDEssaisException extends Exception {

    private final long attenteS;

    public TropDEssaisException(long attenteS) {
        super("trop d'essais : reessayer plus tard");
        this.attenteS = attenteS;
    }

    /** secondes a attendre avant un nouvel essai */
    public long getAttenteS() {
        return attenteS;
    }
}
