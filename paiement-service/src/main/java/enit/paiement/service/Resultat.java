package enit.paiement.service;

/** Une ressource, et si elle vient d'etre creee (201) ou rejouee (200). */
public class Resultat<T> {

    private final T valeur;
    private final boolean nouveau;

    Resultat(T valeur, boolean nouveau) {
        this.valeur = valeur;
        this.nouveau = nouveau;
    }

    public T getValeur() {
        return valeur;
    }

    public boolean isNouveau() {
        return nouveau;
    }
}
