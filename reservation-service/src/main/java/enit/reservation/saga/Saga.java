package enit.reservation.saga;

import enit.reservation.domain.Etat;
import enit.reservation.domain.Reservation;

/**
 * Orchestrateur : vol -> hotel -> paiement, compensation en ordre inverse.
 * Le paiement est la transaction pivot, placee en dernier.
 */
public class Saga {

    public static final int MAX_TENTATIVES = 3;

    private final Partenaires partenaires;
    private final Journal journal;

    public Saga(Partenaires partenaires, Journal journal) {
        this.partenaires = partenaires;
        this.journal = journal;
    }

    /** Fait avancer la reservation jusqu'a un etat terminal ou une panne. */
    public void avancer(Reservation r) {
        if (r.getEtat().terminal()) {
            return;
        }
        // Un appel etait en cours lors d'un arret brutal : issue inconnue.
        if (r.getEnCours() != null) {
            String op = r.getEnCours();
            r.setEnCours(null);
            // liberation peut-etre deja faite : ne surtout pas la rejouer
            if (op.equals(Operation.LIBERER_HOTEL.name())) {
                r.setChambrePrise(false);
            }
            if (op.equals(Operation.LIBERER_VOL.name())) {
                r.setVolPris(false);
            }
            douteux(r, "arret pendant " + op);
        }
        boolean continuer = true;
        while (continuer && !r.getEtat().terminal()) {
            switch (r.getEtat()) {
                case EN_ATTENTE:
                    continuer = etape(r, Operation.RESERVER_VOL, Etat.VOL_RESERVE);
                    break;
                case VOL_RESERVE:
                    continuer = etape(r, Operation.RESERVER_HOTEL, Etat.HOTEL_RESERVE);
                    break;
                case HOTEL_RESERVE:
                    continuer = etape(r, Operation.PAYER, Etat.CONFIRMEE);
                    break;
                default:
                    continuer = compenser(r);
            }
        }
    }

    private Resultat appeler(Reservation r, Operation op) {
        r.setEnCours(op.name()); // journalise l'intention AVANT l'appel
        journal.enregistrer(r);
        Resultat res = partenaires.appeler(op, r);
        r.setEnCours(null);
        return res;
    }

    private boolean etape(Reservation r, Operation op, Etat suivant) {
        switch (appeler(r, op)) {
            case OK:
                if (op == Operation.RESERVER_VOL) {
                    r.setVolPris(true);
                }
                if (op == Operation.RESERVER_HOTEL) {
                    r.setChambrePrise(true);
                }
                r.setTentatives(0);
                r.setEtat(suivant);
                break;
            case REFUS:
                annuler(r, op + " refuse");
                break;
            case INJOIGNABLE:
                r.setTentatives(r.getTentatives() + 1);
                if (r.getTentatives() < MAX_TENTATIVES) {
                    journal.enregistrer(r);
                    return false; // nouvel essai au prochain passage
                }
                annuler(r, op + " : service injoignable");
                break;
            default:
                douteux(r, op + " : issue inconnue");
        }
        journal.enregistrer(r);
        return true;
    }

    private void annuler(Reservation r, String motif) {
        r.setMotif(motif);
        r.setTentatives(0);
        r.setEtat(Etat.COMPENSATION);
    }

    private void douteux(Reservation r, String motif) {
        r.setAVerifier(true);
        annuler(r, motif);
    }

    /** Ne compense que ce dont on est SUR ; rejoue tant que le service est injoignable. */
    private boolean compenser(Reservation r) {
        if (r.isChambrePrise()) {
            return liberer(r, Operation.LIBERER_HOTEL);
        }
        if (r.isVolPris()) {
            return liberer(r, Operation.LIBERER_VOL);
        }
        r.setEtat(r.isAVerifier() ? Etat.A_VERIFIER : Etat.ANNULEE);
        journal.enregistrer(r);
        return true;
    }

    private boolean liberer(Reservation r, Operation op) {
        Resultat res = appeler(r, op);
        if (res == Resultat.INJOIGNABLE) {
            journal.enregistrer(r);
            return false;
        }
        if (res != Resultat.OK) {
            // rejouer risquerait une double liberation : controle manuel
            r.setAVerifier(true);
            r.setMotif(r.getMotif() + " ; " + op + " non confirmee");
        }
        if (op == Operation.LIBERER_HOTEL) {
            r.setChambrePrise(false);
        } else {
            r.setVolPris(false);
        }
        journal.enregistrer(r);
        return true;
    }
}
