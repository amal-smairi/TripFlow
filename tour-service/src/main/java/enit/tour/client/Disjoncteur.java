package enit.tour.client;

/**
 * Circuit breaker : apres {seuil} echecs techniques consecutifs, le circuit s'ouvre et les
 * appels sont refuses tout de suite. Apres {ouvertureMs}, un seul appel d'essai est autorise :
 * s'il reussit le circuit se referme, sinon il se rouvre.
 */
public class Disjoncteur {

    private final int seuil;
    private final long ouvertureMs;
    private int echecs;
    private long ouvertDepuis;

    public Disjoncteur(int seuil, long ouvertureMs) {
        this.seuil = seuil;
        this.ouvertureMs = ouvertureMs;
    }

    public synchronized boolean autorise() {
        if (echecs < seuil) {
            return true;
        }
        long maintenant = System.currentTimeMillis();
        if (maintenant - ouvertDepuis >= ouvertureMs) {
            // demi-ouvert : on laisse passer cet essai et on bloque les suivants
            ouvertDepuis = maintenant;
            return true;
        }
        return false;
    }

    public synchronized void succes() {
        echecs = 0;
    }

    public synchronized void echec() {
        echecs++;
        if (echecs >= seuil) {
            ouvertDepuis = System.currentTimeMillis();
        }
    }
}
