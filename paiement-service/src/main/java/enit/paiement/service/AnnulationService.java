package enit.paiement.service;

import java.util.List;
import java.util.UUID;
import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.transaction.Transactional;
import enit.paiement.api.dto.AnnulationResponse;
import enit.paiement.domain.Paiement;
import enit.paiement.domain.Remboursement;
import enit.paiement.domain.StatutPaiement;
import enit.paiement.exceptions.ConflitException;
import enit.paiement.exceptions.EntityNotFoundException;
import enit.paiement.exceptions.InvalidOperationException;
import enit.paiement.repository.CompteRepository;
import enit.paiement.repository.PaiementRepository;
import enit.paiement.repository.ReservationAnnuleeRepository;

/** Compensation du paiement d'une reservation. Rejouable sans risque de double remboursement. */
@ApplicationScoped
public class AnnulationService {

    @Inject
    CompteRepository comptes;
    @Inject
    PaiementRepository paiements;
    @Inject
    ReservationAnnuleeRepository annulations;
    @Inject
    PaiementService paiementService;
    @Inject
    RemboursementService remboursements;

    @Transactional(rollbackOn = Exception.class)
    public AnnulationResponse annuler(UUID reservationId, UUID compteId)
            throws EntityNotFoundException, InvalidOperationException, ConflitException {
        if (compteId == null) {
            throw new InvalidOperationException("compteId est obligatoire");
        }
        // meme verrou que payer() : un paiement tardif passe soit avant, soit apres l'annulation
        comptes.verrouiller(compteId);

        List<Paiement> liste = paiements.findByReservation(reservationId);
        if (liste.stream().anyMatch(p -> !p.getCompteId().equals(compteId))) {
            throw new ConflitException("cette reservation est payee par un autre compte");
        }
        annulations.marquer(reservationId);

        AnnulationResponse reponse = new AnnulationResponse();
        reponse.reservationId = reservationId;
        // les paiements REFUSE sont ignores s'il en existe un autre
        Paiement p = liste.stream().filter(x -> x.getStatut() != StatutPaiement.REFUSE).findFirst()
                .orElse(liste.isEmpty() ? null : liste.get(0));
        if (p == null) {
            return reponse;
        }
        if (p.getStatut() == StatutPaiement.REUSSI) {
            remboursements.rembourser(p.getId(), null, "annulation de la reservation",
                    "annulation-" + reservationId);
        } else if (p.getStatut() == StatutPaiement.EN_ATTENTE) {
            paiementService.refuser(p.getId());
        }
        reponse.paiementId = p.getId();
        reponse.statut = p.getStatut();
        List<Remboursement> faits = remboursements.findByPaiement(p.getId());
        if (!faits.isEmpty()) {
            reponse.remboursementId = faits.get(faits.size() - 1).getId();
        }
        return reponse;
    }
}
