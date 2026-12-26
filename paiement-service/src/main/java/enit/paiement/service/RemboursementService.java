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
import enit.paiement.repository.RemboursementRepository;
import enit.paiement.repository.TransactionRepository;

@ApplicationScoped
public class RemboursementService {

    @Inject
    RemboursementRepository remboursements;
    @Inject
    CompteRepository comptes;
    @Inject
    TransactionRepository transactions;
    @Inject
    PaiementService paiementService;
    @Inject
    CompteService compteService;
    @Inject
    IdempotenceService idempotence;

    /** montant null : rembourse tout ce qui reste (remboursement total). */
    @Transactional(rollbackOn = Exception.class)
    public Resultat<Remboursement> rembourser(UUID paiementId, BigDecimal montant, String motif, String cle)
            throws EntityNotFoundException, InvalidOperationException, ConflitException {
        idempotence.obligatoire(cle);
        if (montant != null) {
            Regles.montant(montant);
        }
        Regles.texte(motif, "motif");

        // le verrou garantit que deux remboursements simultanes ne depassent pas le montant paye
        Paiement p = paiementService.verrouiller(paiementId);
        String empreinte = "rembourser|" + paiementId + "|"
                + (montant == null ? "total" : montant.stripTrailingZeros().toPlainString());
        RequeteIdempotente deja = idempotence.dejaExecutee(cle, empreinte);
        if (deja != null) {
            return new Resultat<>(findById(deja.getRessourceId()), false);
        }
        if (p.getStatut() != StatutPaiement.REUSSI) {
            throw new ConflitException("remboursement impossible : statut " + p.getStatut());
        }
        BigDecimal reste = p.getMontant().subtract(remboursements.totalRembourse(paiementId));
        BigDecimal somme = montant == null ? reste : montant;
        if (somme.compareTo(reste) > 0) {
            throw new InvalidOperationException("montant superieur au reste remboursable : "
                    + reste.toPlainString());
        }

        boolean surSolde = p.getMethodePaiement() == MethodePaiement.SOLDE_COMPTE;
        if (surSolde) {
            Compte c = comptes.find(p.getCompteId());
            if (c == null) {
                throw new EntityNotFoundException("compte introuvable");
            }
            compteService.ajouter(c, somme);
        }
        Remboursement r = new Remboursement(paiementId, somme, motif, StatutRemboursement.REUSSI);
        remboursements.persist(r);
        transactions.persist(new Transaction(paiementId, p.getCompteId(), TypeTransaction.REMBOURSEMENT,
                somme, StatutTransaction.REUSSI, surSolde, motif));
        if (somme.compareTo(reste) == 0) {
            p.changerStatut(StatutPaiement.REMBOURSE);
        }
        idempotence.memoriser(cle, empreinte, r.getId());
        return new Resultat<>(r, true);
    }

    public Remboursement findById(UUID id) throws EntityNotFoundException {
        Remboursement r = remboursements.find(id);
        if (r == null) {
            throw new EntityNotFoundException("remboursement introuvable");
        }
        return r;
    }

    public List<Remboursement> findAll() {
        return remboursements.findAll();
    }

    public List<Remboursement> findByPaiement(UUID paiementId) throws EntityNotFoundException {
        paiementService.findById(paiementId);
        return remboursements.findByPaiement(paiementId);
    }

    public BigDecimal totalRembourse(UUID paiementId) {
        return remboursements.totalRembourse(paiementId);
    }
}
