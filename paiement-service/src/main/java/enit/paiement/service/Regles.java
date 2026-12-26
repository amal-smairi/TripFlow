package enit.paiement.service;

import java.math.BigDecimal;

import enit.paiement.exceptions.InvalidOperationException;

/** Validations communes. */
final class Regles {

    /** Plus grande valeur d'une colonne numeric(19,2). */
    static final BigDecimal MAXIMUM = new BigDecimal("99999999999999999.99");

    private Regles() {
    }

    static void montant(BigDecimal montant) throws InvalidOperationException {
        if (montant == null || montant.signum() <= 0) {
            throw new InvalidOperationException("le montant doit etre strictement positif");
        }
        format(montant);
    }

    /** Refuse ce que la base arrondirait ou rejetterait en silence. */
    static void format(BigDecimal montant) throws InvalidOperationException {
        if (montant.compareTo(MAXIMUM) > 0) {
            throw new InvalidOperationException("montant trop grand");
        }
        if (montant.stripTrailingZeros().scale() > 2) {
            throw new InvalidOperationException("le montant a au plus 2 decimales");
        }
    }

    static void texte(String valeur, String champ) throws InvalidOperationException {
        if (valeur != null && valeur.length() > 255) {
            throw new InvalidOperationException(champ + " : 255 caracteres au maximum");
        }
    }
}
