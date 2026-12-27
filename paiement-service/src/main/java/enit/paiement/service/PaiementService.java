package enit.paiement.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.transaction.Transactional;

import enit.paiement.domain.*;
import enit.paiement.exceptions.*;
import enit.paiement.repository.CompteRepository;
import enit.paiement.repository.PaiementRepository;
import enit.paiement.repository.ReservationAnnuleeRepository;
import enit.paiement.repository.TransactionRepository;

/**
 * SOLDE_COMPTE debite le compte tout de suite. CARTE est acceptee tout de suite (simulation, sans
 * passerelle bancaire). VIREMENT reste EN_ATTENTE jusqu'a confirmer() ou refuser().
 */
@ApplicationScoped
public class PaiementService {

    @Inject
    PaiementRepository paiements;
    @Inject
    CompteRepository comptes;
    @Inject
    ReservationAnnuleeRepository annulations;
    @Inject
    TransactionRepository transactions;
    @Inject
    CompteService compteService;
    @Inject
    IdempotenceService idempotence;

    @Transactional(rollbackOn = Exception.class)
    public Resultat<Paiement> payer(UUID compteId, UUID reservationId, BigDecimal montant,
            MethodePaiement methode, String description, String cle, UUID clientId)
            throws EntityNotFoundException, InvalidOperationException, ConflitException, AccesRefuseException {
        idempotence.obligatoire(cle);
        if (compteId == null || reservationId == null || methode == null) {
            throw new InvalidOperationException("compteId, reservationId et methodePaiement sont obligatoires");
        }
        Regles.montant(montant);
        Regles.texte(description, "description");

        Compte compte = comptes.verrouiller(compteId);
        if (compte == null) {
            throw new EntityNotFoundException("compte introuvable");
        }
        compteService.verifierProprietaire(compte, clientId);
        String empreinte = "payer|" + compteId + "|" + reservationId + "|"
                + montant.stripTrailingZeros().toPlainString() + "|" + methode;
        RequeteIdempotente deja = idempotence.dejaExecutee(cle, empreinte);
        if (deja != null) {
            return new Resultat<>(findById(deja.getRessourceId()), false);
        }
        if (annulations.existe(reservationId)) {
            throw new ConflitException("reservation annulee : paiement refuse");
        }
        if (paiements.reservationActive(reservationId)) {
            throw new ConflitException("un paiement existe deja pour cette reservation");
        }

        Paiement p = new Paiement(compteId, reservationId, montant, methode, description);
        boolean surSolde = methode == MethodePaiement.SOLDE_COMPTE;
        if (surSolde && !compteService.soldeSuffisant(compte, montant)) {
            p.changerStatut(StatutPaiement.REFUSE);
        } else if (methode == MethodePaiement.VIREMENT) {
            p.changerStatut(StatutPaiement.EN_ATTENTE);
        } else {
            p.changerStatut(StatutPaiement.REUSSI);
        }
        paiements.persist(p);
        if (surSolde && p.getStatut() == StatutPaiement.REUSSI) {
            compte.setSolde(compte.getSolde().subtract(montant));
        }
        tracer(p, p.getStatut() == StatutPaiement.REFUSE ? "solde insuffisant" : "paiement " + methode);
        idempotence.memoriser(cle, empreinte, p.getId());
        return new Resultat<>(p, true);
    }

    /** Virement recu. Sans effet s'il est deja confirme. */
    @Transactional(rollbackOn = Exception.class)
    public Paiement confirmer(UUID id) throws EntityNotFoundException, ConflitException {
        return terminer(id, StatutPaiement.REUSSI, "virement confirme");
    }

    /** Virement rejete. Sans effet s'il est deja refuse. */
    @Transactional(rollbackOn = Exception.class)
    public Paiement refuser(UUID id) throws EntityNotFoundException, ConflitException {
        return terminer(id, StatutPaiement.REFUSE, "virement refuse");
    }

    private Paiement terminer(UUID id, StatutPaiement cible, String description)
            throws EntityNotFoundException, ConflitException {
        Paiement p = verrouiller(id);
        if (p.getStatut() == cible) {
            return p;
        }
        if (p.getStatut() != StatutPaiement.EN_ATTENTE) {
            throw new ConflitException("operation impossible : statut " + p.getStatut());
        }
        p.changerStatut(cible);
        tracer(p, description);
        return p;
    }

    /** Verrouille le compte puis le paiement, toujours dans cet ordre (pas d'interblocage). */
    public Paiement verrouiller(UUID paiementId) throws EntityNotFoundException {
        UUID compteId = paiements.compteDe(paiementId);
        if (compteId == null) {
            throw new EntityNotFoundException("paiement introuvable");
        }
        comptes.verrouiller(compteId);
        return paiements.verrouiller(paiementId);
    }

    private void tracer(Paiement p, String description) {
        StatutTransaction statut = StatutTransaction.valueOf(
                p.getStatut() == StatutPaiement.REMBOURSE ? "REUSSI" : p.getStatut().name());
        boolean impacte = p.getMethodePaiement() == MethodePaiement.SOLDE_COMPTE
                && statut == StatutTransaction.REUSSI;
        transactions.persist(new Transaction(p.getId(), p.getCompteId(), TypeTransaction.DEBIT,
                p.getMontant(), statut, impacte, description));
    }

    public Paiement findById(UUID id) throws EntityNotFoundException {
        Paiement p = paiements.find(id);
        if (p == null) {
            throw new EntityNotFoundException("paiement introuvable");
        }
        return p;
    }

    public List<Paiement> findAll() {
        return paiements.findAll();
    }

    public List<Paiement> findByCompte(UUID compteId) {
        return paiements.findByCompte(compteId);
    }

    public List<Paiement> findByReservation(UUID reservationId) {
        return paiements.findByReservation(reservationId);
    }
}
